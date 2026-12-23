#!/bin/bash
# API 하나를 호출할 때 실행되는 SQL 수를 센다. STATS=1 perf/run-app.sh 로 띄운 서버에서 쓴다.
#   perf/count-queries.sh [회원번호] [여행번호]
set -euo pipefail
cd "$(dirname "$0")/.."
LOG=build/perf-app-sql.log
BASE=http://localhost:8081
MEMBER=${1:-1}
TRIP=${2:-2}
JAR=$(mktemp)
trap 'rm -f "$JAR"' EXIT

curl -s -c "$JAR" -o /dev/null -X POST "$BASE/api/v1/auth/login" -H 'Content-Type: application/json' \
  -d "{\"email\":\"perf${MEMBER}@test.local\",\"password\":\"Perf1234!\"}"

count() {
  local name=$1 path=$2
  local before after
  sleep 0.3
  before=$(grep -c 'org.hibernate.SQL' "$LOG" || true)
  curl -s -b "$JAR" -o /dev/null "$BASE$path"
  sleep 0.3
  after=$(grep -c 'org.hibernate.SQL' "$LOG" || true)
  printf '%-14s %4d\n' "$name" $((after - before))
}

count trips "/api/v1/trips?status=ALL&page=0&size=10"
count trip "/api/v1/trips/$TRIP"
count items "/api/v1/trips/$TRIP/items"
count allowance "/api/v1/trips/$TRIP/allowance"
count tax-estimate "/api/v1/trips/$TRIP/tax-estimate"
count tax-split "/api/v1/trips/$TRIP/tax-split"
count receipts "/api/v1/trips/$TRIP/receipts"
count exchange-rate "/api/v1/exchange-rates?from=USD&to=KRW&date=2026-08-10&jurisdiction=KR"
