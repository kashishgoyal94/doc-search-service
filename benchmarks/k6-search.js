import http from 'k6/http';
import { check, sleep } from 'k6';
import { Trend } from 'k6/metrics';

const searchLatency = new Trend('search_latency', true);

export const options = {
  scenarios: {
    search_load: {
      executor: 'ramping-vus',
      startVUs: 0,
      stages: [
        { duration: '30s', target: 20 },
        { duration: '1m', target: 50 },
        { duration: '30s', target: 0 },
      ],
    },
  },
  thresholds: {
    http_req_failed: ['rate<0.01'],
    search_latency: ['p(95)<500'],
  },
};

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';
const TENANT = __ENV.TENANT || 'tenant-bench';
const QUERIES = ['revenue', 'engineering', 'legal', 'quarterly', 'ops', 'benchmark'];

export default function () {
  const q = QUERIES[Math.floor(Math.random() * QUERIES.length)];
  const url = `${BASE_URL}/search?q=${q}&tenant=${TENANT}&page=0&size=10`;
  const res = http.get(url);

  check(res, {
    'status is 200': (r) => r.status === 200,
    'has results array': (r) => r.json('results') !== undefined,
    'has tag facets': (r) => r.json('tagFacets') !== undefined,
  });

  searchLatency.add(res.timings.duration);
  sleep(0.1);
}

export function handleSummary(data) {
  const p50 = data.metrics.search_latency?.values?.['p(50)'] ?? data.metrics.http_req_duration?.values?.['p(50)'];
  const p95 = data.metrics.search_latency?.values?.['p(95)'] ?? data.metrics.http_req_duration?.values?.['p(95)'];
  const p99 = data.metrics.search_latency?.values?.['p(99)'] ?? data.metrics.http_req_duration?.values?.['p(99)'];
  const rps = data.metrics.http_reqs?.values?.rate;

  return {
    stdout: [
      '',
      '=== Doc Search Benchmark Summary ===',
      `requests/sec: ${rps?.toFixed(1) ?? 'n/a'}`,
      `search p50: ${p50?.toFixed(1) ?? 'n/a'} ms`,
      `search p95: ${p95?.toFixed(1) ?? 'n/a'} ms`,
      `search p99: ${p99?.toFixed(1) ?? 'n/a'} ms`,
      '',
      'Copy these numbers into docs/benchmarks.md after a run.',
      '',
    ].join('\n'),
  };
}
