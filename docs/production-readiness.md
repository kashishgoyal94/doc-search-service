# Production Readiness Analysis

## Scalability — handling 100x growth

- **Elasticsearch:** move from single-node (prototype) to a multi-node
  cluster with index sharding sized for projected volume (e.g. 1B docs →
  shard count planned so each shard stays under ~50GB, the commonly cited
  ES sizing guideline). Add dedicated hot/warm/cold tiers: recent/frequently
  searched docs on fast SSD nodes, older docs on cheaper warm nodes via
  ILM (Index Lifecycle Management) policies.
- **PostgreSQL:** partition the `documents` table by `tenant_id` hash or
  range once a single table can't hold row counts comfortably; add read
  replicas for the `GET /documents/{id}` path if read volume on Postgres
  grows independently of search volume.
- **App tier:** already stateless and horizontally scalable; add
  Kubernetes HPA on CPU + a custom metric (queue depth or request latency)
  so scale-out reacts to indexing backlog, not just CPU.
- **Queue:** if RabbitMQ throughput becomes the bottleneck or multiple
  consumers need independent replay (analytics, audit), migrate the
  indexing pipeline to Kafka — partition by tenant_id to preserve
  per-tenant ordering while parallelizing across partitions.
- **Noisy-tenant isolation:** a single very large tenant indexing
  aggressively shouldn't starve smaller tenants' indexing latency —
  per-tenant queue priority or separate queues for top-tier tenants is a
  lever to add here.

## Resilience

- **Circuit breakers:** wrap the Elasticsearch client calls with
  Resilience4j — if ES is degraded, fail fast and serve stale cached
  results (if available) rather than letting search requests pile up and
  exhaust the app's thread pool.
- **Retries:** indexing consumer retries with exponential backoff before
  dead-lettering (currently dead-letters immediately on first failure in
  the prototype — production needs a bounded retry count, e.g. 3 attempts
  with backoff, before DLQ).
- **Failover:** ES cluster needs ≥3 master-eligible nodes for quorum;
  Postgres needs a standby with automated failover (e.g. Patroni or a
  managed service like RDS Multi-AZ); RabbitMQ needs a mirrored/quorum
  queue setup across ≥3 nodes.
- **Graceful degradation:** if Redis is down, fall back to direct ES
  queries (slower, but the system stays up) rather than failing every
  search request — current code's `@Cacheable` would need a fallback
  wrapper for this instead of letting a Redis exception propagate.

## Security

- **AuthN/AuthZ:** replace the trusted `X-Tenant-Id` header with JWT
  validation at the gateway (or in-app via Spring Security
  `OAuth2ResourceServer`); derive `tenantId` from a verified token claim,
  never from a client-supplied header directly.
- **Encryption:** TLS termination at the load balancer/ingress for
  encryption in transit; Postgres and ES both support encryption at rest
  (cloud-managed services typically enable this by default — verify, don't
  assume).
- **API security:** input validation (already partially in place via
  `@Valid`), output encoding to prevent stored-XSS if search results are
  rendered in a browser client, and an API gateway-level WAF for basic
  injection/abuse protection.
- **Tenant isolation as a security boundary:** the term-filter approach
  documented in the architecture doc is the main defense against
  cross-tenant data leakage — this should be covered by integration tests
  that explicitly attempt cross-tenant reads and assert they fail.

## Observability

- **Metrics:** Micrometer + Prometheus (already wired) for request
  latency histograms (p50/p95/p99 per endpoint), queue depth, cache hit
  ratio, ES query latency — the SLA target (sub-500ms p95) should be a
  Grafana alert, not just a number in this doc.
- **Logging:** structured JSON logs with `tenantId` and `requestId` as
  fields on every log line, shipped to a central store (ELK or a managed
  equivalent) for cross-service correlation.
- **Distributed tracing:** OpenTelemetry (dependency already included)
  with spans across the API → queue → indexing consumer boundary, so a
  slow index can be traced end-to-end rather than guessed at.

## Performance

- **Index management:** force-merge segments during low-traffic windows,
  tune refresh_interval upward (e.g. 5s instead of 1s default) if
  near-real-time search isn't required, to reduce indexing overhead.
- **Query optimization:** avoid wildcard/leading-wildcard queries (they're
  slow at scale); pre-compute common facet aggregations; consider
  `search_after` instead of `from/size` pagination once result sets get
  deep, since `from/size` degrades for high page numbers.
- **DB optimization:** the existing `tenant_id` index plus a composite
  `(tenant_id, index_status)` index supports the main lookup patterns;
  monitor `pg_stat_statements` for any slow queries that emerge once data
  volume grows past the prototype's scale.

## Operations

- **Deployment:** blue-green or canary rollout via the Kubernetes
  ingress/service mesh, with automated rollback on error-rate spike.
- **Zero-downtime updates:** readiness/liveness probes (Spring Boot
  Actuator probes are already enabled in `application.yml`) so the load
  balancer never routes traffic to a pod still starting up; rolling
  deployments with `maxUnavailable: 0`.
- **Backup/recovery:** automated Postgres backups (point-in-time recovery)
  and ES snapshots to object storage on a schedule; periodic restore
  drills, not just backup-and-hope.

## Cost optimization (cloud deployment)

Rough monthly estimates for a **production-shaped** deployment at moderate
scale (~10M documents, ~500 req/s peak search). Prices vary by region and
commitment; figures use US-East on-demand list pricing as an order-of-magnitude
guide (Q2 2026).

| Component | Prototype (dev) | Production (optimized) | Optimization levers |
|-----------|-----------------|------------------------|---------------------|
| App (Spring Boot) | 1 × small container | 3–6 × `c6i.large` spot (≈ $45/mo each) | Spot/preemptible for stateless tier; HPA min=2 not 6 overnight |
| Elasticsearch | 1 × 2 GB single node | 3 × `r6g.large.search` hot + warm ILM tier | Warm/cold nodes for old docs; right-size shards to ~30–50 GB; avoid over-sharding |
| PostgreSQL | 1 × `db.t4g.micro` | 1 × `db.r6g.large` Multi-AZ + 1 read replica | Reserved Instances (1-yr) ~35% off; replica only if GET-by-id load warrants it |
| Redis | 1 × cache.t4g.micro | 2 × `cache.r6g.large` (cache + rate-limit split) | Separate clusters prevent rate-limit eviction of search cache |
| RabbitMQ | 1 × small | 3-node quorum queue cluster OR Amazon MQ | Migrate high-volume indexing to MSK/Kafka only when replay/fan-out justifies cost |
| Egress / LB | minimal | ALB + CloudFront for API edge | Cache static OpenAPI assets; compress JSON responses |
| **Estimated total** | **~$80–120/mo** | **~$2,800–4,500/mo** | **~30–40% savings** with 1-yr RIs + spot app tier + ILM |

**Top three savings actions:**

1. **Elasticsearch ILM** — move docs older than 90 days to warm nodes
   (`ultrawarm` on AWS OpenSearch); cuts search storage cost ~60% for
   archival corpora while keeping hot tier fast.
2. **Spot instances for the app tier** — stateless pods tolerate interruption;
   pair with PDB `minAvailable: 1` and multiple AZs. Not suitable for ES data
   nodes without careful orchestration.
3. **Right-size Redis** — prototype shares one cluster for cache + rate limits;
   production should split so a rate-limit spike cannot evict high-value search
   cache entries (and you can scale each independently).

**GCP / Azure equivalents:** GKE + Memorystore + Cloud SQL + Elastic Cloud
follow the same pattern — managed ES/OpenSearch is often cheaper operationally
than self-running ES on VMs once SRE time is included.

## SLA — achieving 99.95% availability

99.95% allows ~21.6 minutes of downtime/month. That requires:
- No single point of failure in any dependency (ES, Postgres, Redis,
  RabbitMQ all need redundancy as above).
- Health checks wired into the load balancer so a degraded pod is pulled
  from rotation automatically.
- A documented incident response runbook and on-call rotation — tooling
  alone doesn't achieve an SLA without a process behind it.
- Graceful degradation paths (cache fallback, circuit breakers) so a
  single dependency outage doesn't become a total outage.
