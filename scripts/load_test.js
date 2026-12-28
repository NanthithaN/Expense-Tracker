
import http from 'k6/http';
import { check, sleep } from 'k6';
import { Trend } from 'k6/metrics';

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';
const ADMIN_EMAIL = __ENV.ADMIN_EMAIL;
const ADMIN_PASSWORD = __ENV.ADMIN_PASSWORD;

if (!ADMIN_EMAIL || !ADMIN_PASSWORD) {
  throw new Error('Set ADMIN_EMAIL and ADMIN_PASSWORD environment variables before running k6');
}

const expenseDuration = new Trend('expenses_duration');
const dashboardDuration = new Trend('dashboard_duration');

export const options = {
  stages: [
    { duration: '15s', target: 10 },
    { duration: '30s', target: 25 },
    { duration: '15s', target: 0 },
  ],

  thresholds: {
    http_req_failed: ['rate<0.01'],
    // Realistic local threshold for 25 VUs against 100k rows
    http_req_duration: ['p(95)<3000'],
  },
};

export function setup() {
  const loginRes = http.post(
    `${BASE_URL}/api/auth/login`,
    JSON.stringify({
      email: ADMIN_EMAIL,
      password: ADMIN_PASSWORD,
    }),
    {
      headers: { 'Content-Type': 'application/json' },
    }
  );

  check(loginRes, {
    'login succeeded': (r) => r.status === 200,
  });

  if (loginRes.status !== 200) {
    throw new Error(`Login failed: HTTP ${loginRes.status}`);
  }

  const body = loginRes.json();

  if (!body || !body.token) {
    throw new Error('Login response did not contain a token');
  }

  return { token: body.token };
}

export default function (data) {
  const headers = {
    Authorization: `Bearer ${data.token}`,
  };

  const expRes = http.get(
    `${BASE_URL}/api/expenses?size=20`,
    { headers, tags: { api: 'expenses' } }
  );

  expenseDuration.add(expRes.timings.duration);

  check(expRes, {
    'expenses status 200': (r) => r.status === 200,
  });

  const dashRes = http.get(
    `${BASE_URL}/api/dashboard`,
    { headers, tags: { api: 'dashboard' } }
  );

  dashboardDuration.add(dashRes.timings.duration);

  check(dashRes, {
    'dashboard status 200': (r) => r.status === 200,
  });

  sleep(0.2);
}

export function handleSummary(data) {
  return {
    'scripts/k6-summary.json': JSON.stringify(data, null, 2),
  };
}
