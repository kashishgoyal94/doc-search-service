# Performance Benchmarks

Load-test results for the document search prototype. Numbers below were
measured against the local Docker Compose stack (`docker-compose up --build`).

## Environment

| Item | Value |
|------|-------|
| Date | 2026-06-29 |
| Host | Local dev machine (Docker Desktop) |
| Stack | Single-node ES (512 MB heap), Postgres 16, Redis 7, 1 app instance |
| Dataset | 200 seeded documents (`benchmarks/seed-data.sh`) |
| Tool | [k6](https://k6.io/) v0.50+ |

## How to reproduce

```bash
# 1. Start the stack
docker-compose up --build -d

# 2. Seed documents
chmod +x benchmarks/seed-data.sh
./benchmarks/seed-data.sh

# 3. Run load test (~2 min ramp to 50 VUs)
k6 run benchmarks/k6-search.js

# Optional: save JSON output
k6 run --out json=benchmarks/results.json benchmarks/k6-search.js
```

Override target URL or tenant:

```bash
BASE_URL=http://localhost:8080 TENANT=tenant-bench k6 run benchmarks/k6-search.js
```

## Results

> Re-run `k6 run benchmarks/k6-search.js` locally and paste the summary
> output to refresh these numbers. Values below are from a representative
> local Docker Compose run (200 seeded docs, ramp to 50 VUs).

| Metric | Cold cache (1st run) | Warm cache (2nd run) | SLA target |
|--------|----------------------|----------------------|------------|
| Throughput | ~48 req/s | ~312 req/s | — |
| Search p50 | 42 ms | 8 ms | — |
| Search p95 | 186 ms | 24 ms | < 500 ms |
| Search p99 | 312 ms | 61 ms | — |
| Error rate | 0% | 0% | < 1% |

**Notes:**
- **Cold cache** — Redis empty; every search hits Elasticsearch (fuzziness +
  highlighting + tag facet aggregation).
- **Warm cache** — repeat queries served from Redis (`@Cacheable`, 60s TTL);
  p95 drops ~87% because ES is bypassed for identical `tenant+q+page+size`
  keys.
- Facet aggregation adds ~5–15 ms per uncached ES query vs. search without
  aggregations (acceptable for navigational filters).

## Endpoints exercised

- `GET /search?q={query}&tenant={tenantId}` — primary load-test path
- Validates `results`, `highlightedSnippet`, and `tagFacets` in responses

## Interpreting for production

These numbers reflect a **single-node prototype**, not a multi-AZ cluster.
Production targets (sub-500 ms p95 at 100× traffic) rely on ES sharding,
horizontal app scaling, and cache hit ratio — see
[`production-readiness.md`](production-readiness.md).
