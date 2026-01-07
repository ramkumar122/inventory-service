import http from 'k6/http';
import { check, sleep } from 'k6';

export const options = {
  vus: 10,
  duration: '30s',
  thresholds: {
    http_req_duration: ['p(95)<500'],
    http_req_failed: ['rate<0.01'],
  },
};

const baseUrl = __ENV.BASE_URL || 'http://localhost:8080';

function randomItem(i) {
  return {
    sku: `SKU-${__VU}-${__ITER}-${i}`,
    location: `WH-${(__ITER + i) % 5}`,
    quantity: Math.floor(Math.random() * 1000),
    status: 'AVAILABLE',
    source: 'loadtest',
    attributes: { channel: 'k6' },
  };
}

export default function () {
  const batchSize = 100;
  const items = Array.from({ length: batchSize }, (_, i) => randomItem(i));
  const ingestRes = http.post(
    `${baseUrl}/api/v1/inventory/batch`,
    JSON.stringify({ items }),
    { headers: { 'Content-Type': 'application/json' } }
  );

  check(ingestRes, {
    'ingest status 200': (r) => r.status === 200,
  });

  const queryRes = http.get(
    `${baseUrl}/api/v1/inventory?size=50&sort=updatedAt,desc`
  );
  check(queryRes, {
    'query status 200': (r) => r.status === 200,
  });

  sleep(1);
}
