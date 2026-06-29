# Enterprise Experience Showcase

## A similar distributed system I've built

At Multiplier, I led the design and development of the compensation reconciliation
and payout system, which processed salary revisions, FX conversions, and
multi-currency payouts for employees across 150+ countries. The system had to
handle different tax rules, currency conversion rates, and payout schedules
simultaneously while maintaining strict accuracy, since we were dealing with
people's actual salaries.

I built RBAC for granular permission control and an analytics service that
finance teams used for audit-ready reporting. The system became a core
differentiator that helped Multiplier close several enterprise clients who
needed multi-country payroll support.

**Parallels to this document search service:** multi-tenant isolation
(per-employer, analogous to per-tenant here), asynchronous processing pipelines
for compensation revisions and FX conversion, and strict consistency on the
write path (idempotency for payout APIs — double-paying an employee is a
correctness failure, not just a UX issue).

## A performance optimization with significant impact

At Amazon, I led the migration of a service from EC2-based deployment to AWS
Fargate with containerized, auto-scaling infrastructure. The original
architecture struggled under peak load during catalog analysis jobs that
crawled competitor data at scale.

After the migration, we scaled capacity to **100,000 concurrent executions**
with no manual intervention. I added SQS-based async processing to decouple
ingestion from processing, which significantly improved throughput and removed
bottlenecks during traffic spikes.

## A critical production incident I resolved

At Multiplier, we once had a reconciliation mismatch where FX conversion rates
applied at payout time differed slightly from the rates locked at approval
time, due to a race condition between rate-fetching and payout execution.
This caused small but unacceptable discrepancies in a subset of multi-currency
payouts.

I traced it to a missing idempotency check combined with a stale cache read,
fixed it by introducing rate-locking at the transaction boundary and adding
reconciliation alerts, and we backfilled the affected payouts. It taught me to
be far more rigorous about consistency guarantees anywhere money or rates are
involved.

## An architectural decision balancing competing concerns

When building the analytics and reporting service at Multiplier, I had to
balance query flexibility for finance teams against the load on our primary
transactional database. Instead of running analytical queries directly against
production tables, I introduced a separate read-optimized data store fed
asynchronously via event streaming, trading some data freshness for system
stability and faster query performance.

This kept the core payroll system fast and reliable while still giving finance
teams the reporting flexibility they needed, without ever putting transactional
integrity at risk.

**Parallel to this prototype:** Postgres as the system of record with
Elasticsearch as a derived, search-optimized projection — same separation of
transactional writes from read-heavy analytical/search workloads.
