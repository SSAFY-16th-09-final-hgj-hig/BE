// 로그인이 몰릴 때 다른 조회 API가 얼마나 밀리는지 잰다.
//   browse: 로그인한 사용자 BROWSE_VUS 명이 여행 목록·상세·품목·세액·환율을 반복 조회
//   login : LOGIN_VUS 명이 계속 로그인 (LOGIN_VUS=0 이면 조회만)
//   LOGIN_VUS=10 BROWSE_VUS=30 DURATION=2m k6 run perf/k6/login-mixed.js
import http from 'k6/http';
import { check } from 'k6';
import exec from 'k6/execution';

const BASE = __ENV.BASE_URL || 'http://localhost:8081';
const LOGIN_VUS = Number(__ENV.LOGIN_VUS ?? 10);
const BROWSE_VUS = Number(__ENV.BROWSE_VUS ?? 30);
const DURATION = __ENV.DURATION || '2m';
const BROWSE_NAMES = ['trips', 'trip', 'items', 'tax-estimate', 'exchange-rate'];

const scenarios = {
  browse: { executor: 'constant-vus', exec: 'browse', vus: BROWSE_VUS, duration: DURATION },
};
if (LOGIN_VUS > 0) {
  scenarios.login = { executor: 'constant-vus', exec: 'loginLoop', vus: LOGIN_VUS, duration: DURATION };
}

export const options = {
  noCookiesReset: true,
  scenarios,
  summaryTrendStats: ['avg', 'p(50)', 'p(95)', 'p(99)', 'max'],
  // API별 응답 시간을 결과에 따로 남기려고 이름마다 기준을 건다 (기준 자체는 느슨하게)
  thresholds: Object.fromEntries([
    ['http_req_failed', ['rate<0.01']],
    ['http_req_duration{scenario:browse}', ['p(95)<5000']],
    ['http_req_duration{name:login}', ['p(95)<5000']],
    ['http_reqs{scenario:browse}', ['count>=0']], // 조회 처리량
    ['http_reqs{name:login}', ['count>=0']],      // 로그인 처리량
    ...BROWSE_NAMES.map((name) => [`http_req_duration{name:${name}}`, ['p(95)<5000']]),
  ]),
};

function login(memberId, name) {
  const res = http.post(`${BASE}/api/v1/auth/login`,
    JSON.stringify({ email: `perf${memberId}@test.local`, password: 'Perf1234!' }),
    { headers: { 'Content-Type': 'application/json' }, tags: { name } });
  check(res, { [`${name} 200`]: (r) => r.status === 200 });
}

function get(path, name) {
  const res = http.get(`${BASE}${path}`, { tags: { name } });
  check(res, { [`${name} 200`]: (r) => r.status === 200 });
  return res;
}

const loggedIn = {};

export function browse() {
  const vu = exec.vu.idInTest;
  if (!loggedIn[vu]) {
    login(vu, 'browse-login'); // 조회 사용자의 첫 로그인은 따로 센다
    loggedIn[vu] = true;
  }
  const content = get('/api/v1/trips?status=ALL&page=0&size=10', 'trips').json('result.content') || [];
  if (content.length === 0) return;
  const tripId = content[exec.scenario.iterationInTest % content.length].tripId;
  get(`/api/v1/trips/${tripId}`, 'trip');
  get(`/api/v1/trips/${tripId}/items`, 'items');
  get(`/api/v1/trips/${tripId}/tax-estimate`, 'tax-estimate');
  get('/api/v1/exchange-rates?from=USD&to=KRW&date=2026-08-10&jurisdiction=KR', 'exchange-rate');
}

export function loginLoop() {
  // 조회 사용자(1~BROWSE_VUS)와 겹치지 않는 회원으로 로그인한다
  const memberId = 1000 + (exec.scenario.iterationInTest % 5000);
  login(memberId, 'login');
}
