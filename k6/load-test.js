import http from 'k6/http';
import { check } from 'k6';
import { Trend, Counter } from 'k6/metrics';
import { scenario } from 'k6/execution';

// YMS Visit Orchestrator load test: full happy path
//   create -> schedule -> arrive -> gate/open -> enter -> dock/assign -> loading/start -> depart
//
// JWT: setup() logs in as admin + operator once, then each request sends a Bearer token.
// RBAC: dock/assign + depart are ADMIN, gate/open + enter + loading/start are OPERATOR.
// Idempotency: POST /api/visits requires a unique Idempotency-Key per iteration.
//
// NOTE: the default rate limiter (100 req/min per user) will return 429 under load.
// For pure performance runs, raise it via YMS_RATE_LIMIT_CAPACITY / disable it
// (YMS_RATE_LIMIT_ENABLED=false) — see README "Rate Limiting".
//
// Run: k6 run k6/load-test.js
// Override target: k6 run -e BASE_URL=http://host:8080 k6/load-test.js

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';

const flowLatency = new Trend('visit_flow_latency', true);
const visitsCompleted = new Counter('visits_completed');

const JSON_HEADERS = { headers: { 'Content-Type': 'application/json' } };

export const options = {
  scenarios: {
    visits: {
      executor: 'constant-arrival-rate',
      rate: 5,
      timeUnit: '1s',
      duration: '30s',
      preAllocatedVUs: 10,
      maxVUs: 20,
    },
  },
  thresholds: {
    // every HTTP request must complete < 500ms at p95
    http_req_duration: ['p(95)<500'],
    // < 1% of requests may fail
    http_req_failed: ['rate<0.01'],
    // end-to-end visit flow p95 under 2s
    visit_flow_latency: ['p(95)<2000'],
  },
};

// Runs once before the scenario: obtain access tokens for both roles.
export function setup() {
  const login = (username, password) => {
    const res = http.post(
      `${BASE_URL}/api/auth/login`,
      JSON.stringify({ username, password }),
      JSON_HEADERS,
    );
    check(res, { [`login ${username}`]: (r) => r.status === 200 });
    return res.json('accessToken');
  };
  return {
    adminToken: login('admin', 'admin'),
    operatorToken: login('operator', 'operator'),
  };
}

export default function (data) {
  const adminHeaders = {
    headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${data.adminToken}` },
  };
  const operatorHeaders = {
    headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${data.operatorToken}` },
  };

  // Global, monotonically increasing iteration counter (unique across VUs).
  const iteration = scenario.iterationInTest;
  // 500 seeded yard slots and 50 seeded docks -> each iteration gets a mostly
  // unique slot/dock, and depart() releases them for reuse.
  const slotId = (iteration % 500) + 1;
  const dockId = (iteration % 50) + 1;

  const createRes = http.post(
    `${BASE_URL}/api/visits`,
    JSON.stringify({
      vehicleId: `TRUCK-${iteration}`,
      driverName: `Driver-${iteration}`,
      slotId: slotId,
    }),
    {
      headers: {
        ...operatorHeaders.headers,
        'Idempotency-Key': `k6-${iteration}`,
      },
    },
  );

  if (!check(createRes, { 'visit created': (r) => r.status === 201 })) {
    return;
  }

  const visitId = createRes.json('id');
  const started = Date.now();

  const post = (path, body, headers) =>
    http.post(
      `${BASE_URL}/api/visits/${visitId}/${path}`,
      body ? JSON.stringify(body) : null,
      headers,
    );

  const scheduleRes = post('schedule', null, operatorHeaders);
  const arriveRes = post('arrive', null, operatorHeaders);
  const gateOpenRes = post('gate/open', null, operatorHeaders);
  const enterRes = post('enter', null, operatorHeaders);
  const dockAssignRes = post('dock/assign', { dockId: dockId }, adminHeaders);
  const loadingRes = post('loading/start', null, operatorHeaders);
  const departRes = post('depart', null, adminHeaders);

  const allOk = [scheduleRes, arriveRes, gateOpenRes, enterRes, dockAssignRes, loadingRes, departRes]
    .every((r) => r.status === 200);

  check(null, { 'full visit flow ok': () => allOk });

  if (allOk) {
    visitsCompleted.add(1);
    flowLatency.add(Date.now() - started);
  }
}
