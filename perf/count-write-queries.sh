#!/bin/bash
# 여행 수정·삭제 한 번에 실행되는 SQL 수를 센다. STATS=1 perf/run-app.sh 로 띄운 서버에서 쓴다.
# 데이터를 바꾸므로 측정마다 다른 회원을 쓴다.
#   perf/count-write-queries.sh <회원번호>
set -euo pipefail
cd "$(dirname "$0")/.."
LOG=build/perf-app-sql.log
BASE=http://localhost:8081
MEMBER=$1
TRIP=$(( (MEMBER - 1) * 10 + 1 ))   # 그 회원의 첫 여행 (품목 20개 중 19개, 영수증 2개)
JAR=$(mktemp)
trap 'rm -f "$JAR"' EXIT

curl -s -c "$JAR" -o /dev/null -X POST "$BASE/api/v1/auth/login" -H 'Content-Type: application/json' \
  -d "{\"email\":\"perf${MEMBER}@test.local\",\"password\":\"Perf1234!\"}"

count() {
  local name=$1; shift
  local before after
  sleep 0.3
  before=$(grep -c 'org.hibernate.SQL' "$LOG" || true)
  curl -s -b "$JAR" -o /dev/null -w "$name HTTP %{http_code}  " "$@"
  sleep 0.3
  after=$(grep -c 'org.hibernate.SQL' "$LOG" || true)
  printf 'SQL %d\n' $((after - before))
}

count trip-update -X PUT "$BASE/api/v1/trips/$TRIP" -H 'Content-Type: application/json' \
  -d '{"title":"수정","departureDate":"2026-08-01","returnDate":"2026-08-10","countryCodes":["US","JP","FR"],"memo":null}'
count trip-delete -X DELETE "$BASE/api/v1/trips/$TRIP"
