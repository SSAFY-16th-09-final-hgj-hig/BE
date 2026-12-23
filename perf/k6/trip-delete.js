// 여행 삭제 API 부하 테스트. 회원마다 자기 여행(품목 20개·영수증 2개)을 하나씩 지운다.
// 데이터를 지우므로 전후 측정에 서로 다른 회원 구간을 쓴다 (같은 모양의 데이터).
//   MEMBER_FROM=8001 k6 run perf/k6/trip-delete.js   (개선 전)
//   MEMBER_FROM=9001 k6 run perf/k6/trip-delete.js   (개선 후)
import http from 'k6/http';
import { check } from 'k6';
import exec from 'k6/execution';

const BASE = __ENV.BASE_URL || 'http://localhost:8081';
const MEMBER_FROM = Number(__ENV.MEMBER_FROM || 8001);
const VUS = Number(__ENV.VUS || 100);

export const options = {
  noCookiesReset: true,
  scenarios: {
    delete: { executor: 'per-vu-iterations', vus: VUS, iterations: 9, maxDuration: '5m' },
  },
  summaryTrendStats: ['avg', 'p(50)', 'p(95)', 'p(99)', 'max'],
  thresholds: {
    http_req_failed: ['rate<0.01'],
    'http_req_duration{name:trip-delete}': ['p(95)<5000'],
    'http_reqs{name:trip-delete}': ['count>=0'],
  },
};

const trips = {};

export default function () {
  const vu = exec.vu.idInTest;
  if (!trips[vu]) {
    const memberId = MEMBER_FROM + vu - 1;
    http.post(`${BASE}/api/v1/auth/login`,
      JSON.stringify({ email: `perf${memberId}@test.local`, password: 'Perf1234!' }),
      { headers: { 'Content-Type': 'application/json' }, tags: { name: 'login' } });
    const res = http.get(`${BASE}/api/v1/trips?status=ALL&page=0&size=20`, { tags: { name: 'trips' } });
    trips[vu] = (res.json('result.content') || []).map((trip) => trip.tripId);
  }
  const tripId = trips[vu][exec.vu.iterationInScenario];
  if (tripId === undefined) return;
  const res = http.del(`${BASE}/api/v1/trips/${tripId}`, null, { tags: { name: 'trip-delete' } });
  check(res, { 'trip-delete 200': (r) => r.status === 200 });
}
