# Architecture Design Document

## 1. High-level architecture

```
                                   ┌─────────────────────┐
                                   │   API Gateway / LB    │
                                   │ (auth, TLS term, WAF) │
                                   └──────────┬───────────┘
                                              │
                          ┌───────────────────┴───────────────────┐
                          │     Document Search Service (N pods)   │
                          │  Spring Boot — stateless, horizontally  │
                          │  scaled behind the LB                  │
                          │                                         │
                          │  TenantInterceptor → RateLimitInterceptor│
                          │  → Controller → Service → Repository    │
                          └──────┬──────────┬──────────┬────────────┘
                                 │          │          │
                  writes/reads  │          │ cache    │ async index
                                 ▼          ▼          ▼
                       ┌──────────────┐ ┌────────┐ ┌──────────────┐
                       │  PostgreSQL   │ │ Redis  │ │  RabbitMQ     │
                       │ (system of    │ │(search │ │ (indexing     │
                       │  record,      │ │ cache +│ │  queue + DLQ) │
                       │  metadata)    │ │ rate   │ └──────┬───────┘
                       └──────────────┘ │ limit) │        │
                                        └────────┘        ▼
                                                  ┌──────────────────┐
                                                  │  Elasticsearch    │
                                                  │  cluster (shared  │
                                                  │  index, tenantId  │
                                                  │  term filter)     │
                                                  └──────────────────┘
```

## 2. Data flow

**Indexing (write path):**

```
  Client                API Service              PostgreSQL        RabbitMQ         Consumer           Elasticsearch
    │                       │                       │                 │                │                     │
    │  POST /documents      │                       │                 │                │                     │
    │──────────────────────>│                       │                 │                │                     │
    │                       │  INSERT (PENDING)     │                 │                │                     │
    │                       │──────────────────────>│                 │                │                     │
    │                       │  publish INDEX msg    │                 │                │                     │
    │                       │─────────────────────────────────────────>│                │                     │
    │  201 Created          │                       │                 │                │                     │
    │<──────────────────────│                       │                 │                │                     │
    │                       │                       │                 │  deliver msg   │                     │
    │                       │                       │                 │───────────────>│                     │
    │                       │                       │  SELECT by id   │                │                     │
    │                       │                       │<────────────────────────────────│                     │
    │                       │                       │                 │                │  index document     │
    │                       │                       │                 │                │────────────────────>│
    │                       │                       │  UPDATE INDEXED │                │                     │
    │                       │                       │<────────────────────────────────│                     │
    │                       │                       │                 │                │                     │
    │                       │                       │                 │  (on failure)  │                     │
    │                       │                       │                 │──────── DLQ ──>│                     │
```

1. Client `POST /documents` → service validates, writes row to Postgres
   (status=PENDING) inside a transaction → returns `201` immediately.
2. Service publishes an `IndexingMessage{documentId, tenantId, INDEX}` to
   RabbitMQ.
3. A consumer reads the message, re-fetches the row from Postgres, builds
   the Elasticsearch document, writes it, then flips Postgres status to
   INDEXED.
4. On repeated consumer failure, the message dead-letters into a DLQ for
   manual/automated replay instead of blocking the queue.

**Search (read path):**

```
  Client                API Service              Redis              Elasticsearch
    │                       │                     │                       │
    │  GET /search?q&tenant │                     │                       │
    │──────────────────────>│                     │                       │
    │                       │  cache lookup       │                       │
    │                       │────────────────────>│                       │
    │                       │                     │                       │
    │                       │  [cache HIT]        │                       │
    │  200 + results        │<────────────────────│                       │
    │<──────────────────────│                     │                       │
    │                       │                     │                       │
    │                       │  [cache MISS]       │                       │
    │                       │  bool query + filter  │                       │
    │                       │─────────────────────────────────────────────>│
    │                       │  results + highlights                     │
    │                       │<─────────────────────────────────────────────│
    │                       │  store (60s TTL)    │                       │
    │                       │────────────────────>│                       │
    │  200 + results        │                     │                       │
    │<──────────────────────│                     │                       │
```

1. Client `GET /search?q=...&tenant=...` (or `X-Tenant-Id` header; both
   must match when supplied together).
2. Service checks Redis for a cached result (`tenantId:query:page:size`
   key, 60s TTL). On hit, returns immediately.
3. On miss, builds an ES bool query: `filter: tenantId term` +
   `must: multi_match(title^2, content, fuzziness=AUTO)`, with highlighting
   on title/content. Stores the result in Redis before returning.

## 3. Storage strategy

- **Elasticsearch** for search: built-in relevance scoring (BM25), analyzers,
  fuzzy matching, and highlighting — reimplementing ranked full-text search
  on top of Postgres FTS would mean giving up tsvector ranking quality and
  built-in fuzzy/typo tolerance, which are explicit requirements here
  (sub-500ms p95 across 10M+ docs, fuzzy search as a bonus feature).
- **PostgreSQL** as the system of record: ES is not ACID and its refresh
  interval (~1s default) makes it a poor place to treat as the only copy
  of a document. Postgres gives durable writes, transactional updates, and
  a place to enforce `tenant_id` as a first-class column with an index,
  rather than relying entirely on ES's filtering.
- **Redis** for two unrelated jobs sharing one cluster for operational
  simplicity in the prototype: (a) search-result cache, (b) rate-limit
  counters. In production these would likely be separate Redis clusters
  so a rate-limit traffic spike can't evict cache entries (different
  eviction/memory pressure profiles).

## 4. API design

| Method | Path | Notes |
|---|---|---|
| POST | `/documents` | Body: `{title, content, tags}`. Header `X-Tenant-Id` required. Returns `201` with the created resource. |
| GET | `/search?q=&tenant=&page=&size=` | Tenant from `tenant` query param and/or `X-Tenant-Id` header (must match if both sent). Fuzzy search, highlighting, tag facets. `size` capped at 100. |
| GET | `/documents/{id}` | 404 if not found *for that tenant* (never leaks existence across tenants). |
| DELETE | `/documents/{id}` | Soft-delete in Postgres, hard-delete from ES index via async queue message. |
| GET | `/actuator/health` | Aggregate + per-dependency status (db, redis, elasticsearch, rabbitmq). |

Example create request:
```json
{
  "title": "Q3 Revenue Report",
  "content": "Quarterly revenue grew 12% driven by enterprise renewals...",
  "tags": "finance,quarterly"
}
```

Example create response (`201 Created`):
```json
{
  "id": "a1b2c3d4-e5f6-7890-abcd-ef1234567890",
  "tenantId": "tenant-acme",
  "title": "Q3 Revenue Report",
  "content": "Quarterly revenue grew 12% driven by enterprise renewals...",
  "tags": "finance,quarterly",
  "indexStatus": "PENDING",
  "createdAt": "2026-06-29T10:15:30Z",
  "updatedAt": "2026-06-29T10:15:30Z"
}
```

Example search response:
```json
{
  "query": "revenue",
  "totalHits": 142,
  "tookMillis": 23,
  "results": [
    {"id": "...", "title": "Q3 Revenue Report", "highlightedSnippet": "...grew 12% driven by <em>revenue</em>...", "score": 8.31}
  ],
  "tagFacets": [
    {"tag": "finance", "count": 87},
    {"tag": "quarterly", "count": 42}
  ]
}
```

## 5. Consistency model and trade-offs

This is an **eventually consistent** system by design:

- Write → search visibility lag: typically <1s (queue drain time + ES
  refresh interval), occasionally longer under backlog. A client that
  reads its own write via `GET /documents/{id}` always sees it
  immediately (Postgres is strongly consistent for that path); only
  *search* visibility lags.
- Delete → search invisibility: we hard-delete from ES synchronously in
  the delete handler's queue message rather than waiting for a
  reindex-from-source cycle, so deleted docs disappear from search fast
  even though the Postgres row is only soft-deleted.
- Cache (60s TTL) adds up to 60s of staleness on top of indexing lag for
  *repeated* identical queries. Acceptable for a document search product;
  would be unacceptable for, e.g., a real-time inventory system — this is
  a domain-specific trade-off, not a universal default.

## 6. Caching strategy by layer

| Layer | What's cached | TTL | Invalidation |
|---|---|---|---|
| Redis (search) | Full search response per tenant+query+page | 60s | TTL only (no purge-on-write — see rationale in code comments) |
| Redis (rate limit) | Per-tenant request counter | 1-2s (window) | Self-expiring |
| ES query cache | ES's own internal filter cache (term filter on tenantId is highly cacheable since it repeats on every query) | ES-managed | ES-managed |
| App-level | None (stateless pods, no local cache) — avoids cache-coherency problems across N horizontally scaled instances | — | — |

## 7. Message queue usage

RabbitMQ is used only for the indexing pipeline (not for the request path
itself). Topic exchange, single routing key, one durable queue with a
DLX/DLQ pair. Chosen over Kafka for this prototype's scale (indexing
throughput is bounded by write QPS, not by replay/fan-out needs); at true
enterprise scale with multiple downstream consumers of "document changed"
events (audit log, analytics, search), Kafka's log-based replay and
multi-consumer-group model would be the better fit — noted as a scaling
path in the Production Readiness doc.

## 8. Multi-tenancy and isolation

- **Identification:** `X-Tenant-Id` header on all endpoints; `GET /search`
  also accepts a `tenant` query param (when both are present they must
  match). Resolved once per request into a `ThreadLocal` (`TenantContext`).
- **Data isolation:** shared Postgres table with a `tenant_id` column +
  index, and a shared ES index with a mandatory `term` filter on
  `tenantId` built into every query at the repository/service layer (not
  left to controllers) — this is the single enforcement point, chosen
  deliberately so isolation can't be bypassed by a careless new endpoint.
- **Why shared index over index-per-tenant:** at 10M+ docs across many
  tenants, one ES index per tenant multiplies shard count and risks
  hitting per-node shard limits and uneven shard sizing (tenants vary
  wildly in document volume). A shared index with routing/filtering scales
  more predictably; very large tenants could later be split into
  dedicated indices as a hybrid approach (noted as a scaling lever, not
  built here).
