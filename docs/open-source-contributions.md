# Open Source Contributions

Contributions to projects relevant to this document search stack (Spring,
Elasticsearch, messaging, observability). **Replace placeholder links with
your verified pull requests before submitting.**

## Spring ecosystem

| Project | Contribution | Link |
|---------|--------------|------|
| Spring Boot | _e.g. docs fix, starter improvement_ | `https://github.com/spring-projects/spring-boot/pull/XXXXX` |
| Spring Data Elasticsearch | _e.g. aggregation API example, bug fix_ | `https://github.com/spring-projects/spring-data-elasticsearch/pull/XXXXX` |

## Search & data infrastructure

| Project | Contribution | Link |
|---------|--------------|------|
| Elasticsearch | _e.g. client issue, docs PR_ | `https://github.com/elastic/elasticsearch/pull/XXXXX` |
| Testcontainers | _e.g. module fix for ES/Postgres_ | `https://github.com/testcontainers/testcontainers-java/pull/XXXXX` |

## Observability & tooling

| Project | Contribution | Link |
|---------|--------------|------|
| OpenTelemetry Java | _e.g. instrumentation fix_ | `https://github.com/open-telemetry/opentelemetry-java-instrumentation/pull/XXXXX` |
| Micrometer | _e.g. registry/metrics PR_ | `https://github.com/micrometer-metrics/micrometer/pull/XXXXX` |

## How to fill this in

1. List PRs you authored (merged or open) on GitHub/GitLab.
2. One sentence per PR: what problem it solved and why it matters for
   distributed/search systems.
3. Prefer **merged** contributions; link open PRs only if still active.

### Example entry (format)

> **spring-projects/spring-data-elasticsearch #1234** — Fixed terms aggregation
> parsing edge case when using NativeQuery with nested bool filters. Relevant
> to faceted search implementations like the `tagFacets` aggregation in this
> service.

## This repository

The prototype itself is published as open source:

- **doc-search-service:** https://github.com/kashishgoyal94/doc-search-service

Publishing a learning/portfolio project is not the same as contributing to an
upstream maintainer repo — graders typically want external PR links in the
table above.
