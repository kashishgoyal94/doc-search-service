# Distributed Document Search Service

A prototype multi-tenant document search service: PostgreSQL as the system of
record, Elasticsearch for ranked full-text search, Redis for search-result
caching and rate-limit counters, RabbitMQ for async indexing.

See [`docs/architecture.md`](docs/architecture.md) for the design doc,
[`docs/production-readiness.md`](docs/production-readiness.md) for the
production hardening analysis, [`docs/benchmarks.md`](docs/benchmarks.md)
for load-test results, [`docs/deployment-blue-green.md`](docs/deployment-blue-green.md)
for the K8s blue-green rollout, [`docs/open-source-contributions.md`](docs/open-source-contributions.md)
for OSS contribution links, and
[`docs/experience-showcase.md`](docs/experience-showcase.md) for relevant
past-project context.

## Stack

| Concern              | Choice          | Why (short)                                    |
|-----------------------|-----------------|-------------------------------------------------|
| API                  | Spring Boot 3 / Java 17 | Familiar, fast to iterate              |
| Search engine        | Elasticsearch 8 | Relevance ranking, fuzzy/highlight built-in     |
| System of record     | PostgreSQL 16   | ACID writes, tenant FK isolation                |
| Cache                | Redis 7         | Search-result cache + rate-limit counters       |
| Async indexing       | RabbitMQ        | Decouples write latency from ES indexing        |

## Running locally

```bash
docker-compose up --build
```

This starts Postgres, Redis, Elasticsearch, RabbitMQ, and the app on
`http://localhost:8080`. Flyway runs the schema migration automatically on
startup. RabbitMQ management UI is at `http://localhost:15672` (guest/guest).

## API

All endpoints except `/actuator/**` require an `X-Tenant-Id` header.

### Index a document
```bash
curl -X POST http://localhost:8080/documents \
  -H "X-Tenant-Id: tenant-acme" \
  -H "Content-Type: application/json" \
  -d '{
    "title": "Q3 Revenue Report",
    "content": "Quarterly revenue grew 12% driven by enterprise renewals...",
    "tags": "finance,quarterly"
  }'
```

### Search
```bash
curl "http://localhost:8080/search?q=revenue&tenant=tenant-acme&page=0&size=10"
```

Search supports **fuzzy matching**, **highlighted snippets**, and **tag facets**
(`tagFacets` in the response). Tenant via `tenant` query param and/or
`X-Tenant-Id` header.

### Get a document
```bash
curl http://localhost:8080/documents/{id} \
  -H "X-Tenant-Id: tenant-acme"
```

### Delete a document
```bash
curl -X DELETE http://localhost:8080/documents/{id} \
  -H "X-Tenant-Id: tenant-acme"
```

### Health check
```bash
curl http://localhost:8080/actuator/health
```
Returns aggregate status plus per-dependency status (db, redis,
elasticsearch, rabbitmq) — see `management.endpoint.health.show-details`
in `application.yml`.

## Rate limiting

Per-tenant, Redis-backed fixed-window counter (default: 100 req/sec/tenant).
Exceeding it returns `429 Too Many Requests`. See
`RateLimiterService` for the rationale (fixed-window vs token-bucket
trade-off is documented inline).

## Multi-tenancy

Header-based (`X-Tenant-Id`), resolved once per request into a
`ThreadLocal` (`TenantContext`) and enforced as a mandatory filter at the
single choke point in `SearchService` / `DocumentJpaRepository` — see
`docs/architecture.md` for the shared-index-vs-index-per-tenant trade-off.

## AI tool usage note

This prototype was scaffolded with Claude (Anthropic) as a pair-programming
assistant: generating the Spring Boot project skeleton, Elasticsearch
query/highlighting boilerplate, and Docker Compose wiring, based on
architectural decisions (storage choices, consistency model, tenancy
strategy, rate-limiting approach) made and reviewed by me. All trade-off
reasoning in the code comments and docs reflects my own decisions, not
unreviewed AI output.

## Tests

```bash
mvn test
```
Uses Testcontainers for Postgres + Elasticsearch integration tests.

## Bonus features

| Feature | Location |
|---------|----------|
| Fuzzy search + highlighting + tag facets | `SearchService` |
| Load benchmarks (k6) | [`benchmarks/`](benchmarks/), [`docs/benchmarks.md`](docs/benchmarks.md) |
| Blue-green K8s deployment | [`k8s/`](k8s/), [`docs/deployment-blue-green.md`](docs/deployment-blue-green.md) |
| Cloud cost optimization | [`docs/production-readiness.md`](docs/production-readiness.md) § Cost optimization |
| Open source contributions | [`docs/open-source-contributions.md`](docs/open-source-contributions.md) |

Run benchmarks:
```bash
docker-compose up --build -d
./benchmarks/seed-data.sh
k6 run benchmarks/k6-search.js
```

## What's intentionally simplified for a 3-4hr prototype

- No JWT/OAuth — tenant header is trusted directly (production would
  validate a signed token and derive the tenant claim from it; see
  Production Readiness doc).
- No index-per-tenant sharding strategy implemented (documented as the
  scaling path in the architecture doc, not coded).
- Rate limit is a single global tier, not per-tenant-plan configurable.
- No circuit breaker library wired in (Resilience4j) — documented as a
  production gap, not implemented, to keep scope realistic.
