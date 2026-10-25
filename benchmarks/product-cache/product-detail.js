// k6 load test: GET /api/v1/products/{id}  (product detail — the Redis-cached endpoint)
// Run twice against product-service: once with CACHE_TYPE=none, once with CACHE_TYPE=redis.
//   k6 run -e LABEL=no-cache  benchmarks/product-cache/product-detail.js
//   k6 run -e LABEL=redis     benchmarks/product-cache/product-detail.js
// Env: BASE_URL (default http://localhost:8082), HOT_SET (ids 1..N, default 500), VUS (50), DURATION (60s)
import http from 'k6/http';
import { check } from 'k6';

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8082';
const HOT_SET = parseInt(__ENV.HOT_SET || '500', 10);
const LABEL = __ENV.LABEL || 'run';

export const options = {
  scenarios: {
    warmup: { executor: 'constant-vus', vus: 10, duration: '10s', tags: { phase: 'warmup' } },
    load: {
      executor: 'constant-vus',
      vus: parseInt(__ENV.VUS || '50', 10),
      duration: __ENV.DURATION || '60s',
      startTime: '10s',
      tags: { phase: 'load' },
    },
  },
  // Only the measured phase counts in the summary thresholds.
  thresholds: {
    'http_req_duration{phase:load}': ['p(95)<2000'],
    'http_req_failed{phase:load}': ['rate<0.01'],
  },
  summaryTrendStats: ['avg', 'min', 'med', 'p(90)', 'p(95)', 'p(99)', 'max'],
};

export default function () {
  // 80/20 skew: 80% of requests hit the hottest 20% of the hot set (realistic catalog traffic).
  const hot = Math.max(1, Math.floor(HOT_SET * 0.2));
  const id = Math.random() < 0.8
    ? 1 + Math.floor(Math.random() * hot)
    : 1 + Math.floor(Math.random() * HOT_SET);
  const res = http.get(`${BASE_URL}/api/v1/products/${id}`, { tags: { name: 'GET /products/{id}' } });
  check(res, { 'status 200': (r) => r.status === 200 });
}

export function handleSummary(data) {
  const d = data.metrics['http_req_duration{phase:load}'] || data.metrics.http_req_duration;
  const reqs = data.metrics['http_reqs'];
  const v = d.values;
  const line = `| ${LABEL} | ${v.avg.toFixed(2)} | ${v.med.toFixed(2)} | ${v['p(95)'].toFixed(2)} | ${v['p(99)'].toFixed(2)} | ${reqs.values.rate.toFixed(1)} |`;
  return {
    stdout: `\n${line}\n(label | avg ms | p50 ms | p95 ms | p99 ms | req/s — paste into benchmarks/product-cache/RESULTS.md)\n`,
    [`benchmarks/product-cache/results-${LABEL}.json`]: JSON.stringify(data, null, 2),
  };
}
