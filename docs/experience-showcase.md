# Enterprise Experience Showcase

> Each section is drafted as a starting point based on patterns you've used
> in recent interview prep (Multiplier payroll/RBAC work). Fill in the
> bracketed specifics — exact scale numbers, incident timelines, dates —
> before submitting, since these should read as verified first-hand
> accounts, not filled-in templates.

## A similar distributed system I've built

At Multiplier, I worked on the multi-country payroll reconciliation
system, which shares real architectural DNA with this assignment:
multi-tenant data isolation (per-employer, analogous to per-tenant here),
asynchronous processing pipelines for compensation revisions and FX
conversion across [X] currencies, and strict consistency requirements on
the payment side (idempotency for payout APIs, since double-paying an
employee is a correctness failure, not just a UX issue). [Add: approximate
scale — number of employers/tenants, request volume, document/record
volume the system handled, and the team size you worked within.]

## A performance optimization with significant impact

[Describe one specific optimization — e.g. a query/index change, caching
layer, async refactor — with a before/after metric: latency reduction,
throughput increase, or cost reduction. Keep it to a measurable before/
after, e.g. "reduced p95 latency on the compensation-revision endpoint
from Xms to Yms by [specific change]," rather than a general description.]

## A critical production incident I resolved

[Describe an incident: what broke, how you detected it (alerting/
monitoring), the immediate mitigation, and the root-cause fix. Frame it
around a distributed-systems failure mode if it fits your real
experience — e.g. a downstream dependency timeout cascading into thread
pool exhaustion, a race condition in concurrent payout processing, or a
data consistency bug surfaced by the Saga/outbox pattern work you've been
preparing on. Specificity here (actual error signatures, actual fix) is
what differentiates this from a generic "I fixed a bug" answer.]

## An architectural decision balancing competing concerns

The RBAC/permissions work at Multiplier is a strong fit here: granular
permission checks (data isolation, least-privilege access across roles)
versus query/request latency (every authorized request needs a
permission check, and naive implementations add a DB round-trip per
check). [Describe the actual trade-off you made — e.g. caching resolved
permissions with a short TTL, denormalizing role-to-permission mappings,
or precomputing permission sets at login rather than per-request — and
why you chose that balance over the alternative.]
