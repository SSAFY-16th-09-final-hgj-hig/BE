// 세관비서 조회 API 부하 테스트
// 사용자가 여행 목록 -> 여행 상세 -> 품목 -> 면세 한도·세액·분배 -> 영수증을 차례로 보는 흐름을 반복한다.
//   k6 run perf/k6/journey.js                      (기본: 50 VU, 2분)
//   VUS=100 DURATION=3m k6 run perf/k6/journey.js
//   SMOKE=1 k6 run perf/k6/journey.js              (VU 1, 1회: 스크립트 확인용)
import http from 'k6/http';
import { check, group } from 'k6';
import exec from 'k6/execution';

const BASE = __ENV.BASE_URL || 'http://localhost:8081';
const MEMBERS = Number(__ENV.MEMBERS || 2000); // 로그인에 쓸 회원 범위 (perf1 ~ perfN)
const smoke = __ENV.SMOKE === '1';

export const options = smoke
  ? { vus: 1, iterations: 2, noCookiesReset: true }
  : {
      noCookiesReset: true, // 로그인 쿠키를 반복마다 지우지 않는다 (VU 하나 = 로그인한 사용자 한 명)
      scenarios: {
        journey: {
          executor: 'constant-vus',
          vus: Number(__ENV.VUS || 50),
          duration: __ENV.DURATION || '2m',
        },
      },
      summaryTrendStats: ['avg', 'p(50)', 'p(95)', 'p(99)', 'max'],
      // API별 응답 시간을 결과에 따로 남기려고 이름마다 기준을 건다 (기준 자체는 느슨하게)
      thresholds: Object.fromEntries([
        ['http_req_failed', ['rate<0.01']],
        ...['trips', 'trip', 'items', 'allowance', 'tax-estimate', 'tax-split', 'receipts', 'exchange-rate']
          .map((name) => [`http_req_duration{name:${name}}`, ['p(95)<5000']]),
      ]),
    };

const loggedIn = {};

function memberIdOf(vu) {
  return ((vu - 1) % MEMBERS) + 1;
}

function login(memberId) {
  const res = http.post(`${BASE}/api/v1/auth/login`,
    JSON.stringify({ email: `perf${memberId}@test.local`, password: 'Perf1234!' }),
    { headers: { 'Content-Type': 'application/json' }, tags: { name: 'login' } });
  check(res, { 'login 200': (r) => r.status === 200 });
}

function get(path, name) {
  const res = http.get(`${BASE}${path}`, { tags: { name } });
  check(res, { [`${name} 200`]: (r) => r.status === 200 });
  return res;
}

export default function () {
  const vu = exec.vu.idInTest;
  const memberId = memberIdOf(vu);
  if (!loggedIn[vu]) {
    login(memberId);
    loggedIn[vu] = true;
  }

  const trips = get('/api/v1/trips?status=ALL&page=0&size=10', 'trips');
  const content = trips.json('result.content') || [];
  if (content.length === 0) return;
  const tripId = content[exec.scenario.iterationInTest % content.length].tripId;

  get(`/api/v1/trips/${tripId}`, 'trip');
  get(`/api/v1/trips/${tripId}/items`, 'items');
  get(`/api/v1/trips/${tripId}/allowance`, 'allowance');
  get(`/api/v1/trips/${tripId}/tax-estimate`, 'tax-estimate');
  get(`/api/v1/trips/${tripId}/tax-split`, 'tax-split');
  get(`/api/v1/trips/${tripId}/receipts`, 'receipts');
  get('/api/v1/exchange-rates?from=USD&to=KRW&date=2026-08-10&jurisdiction=KR', 'exchange-rate');
}
