#!/bin/bash
# 같은 조건으로 부하 테스트를 돌리고 API별 결과를 남긴다.
#   perf/measure.sh <이름>      예) perf/measure.sh 01-batch-fetch
#   SCRIPT=perf/k6/login-mixed.js POOL=5 LOGIN_VUS=10 perf/measure.sh 05-login-before
#   (SCRIPT: k6 시나리오, POOL: 커넥션 풀 크기. 나머지 환경 변수는 k6 스크립트로 그대로 넘어간다)
# 1) 8081 서버를 측정 모드로 다시 띄운다 (SQL 로그 끔)
# 2) 20 VU 20초 예열 -> 50 VU 2분 측정
# 3) perf/results/<이름>.json, <이름>.txt 저장 후 표로 출력
set -euo pipefail
cd "$(dirname "$0")/.."
name=${1:?결과 이름이 필요합니다}

pids=$(lsof -ti:8081 || true)
[ -n "$pids" ] && kill $pids && sleep 3
SCRIPT=${SCRIPT:-perf/k6/journey.js}
nohup perf/run-app.sh > build/perf-app.log 2>&1 &
for _ in $(seq 1 60); do curl -fsS localhost:8081/api/v1/health >/dev/null 2>&1 && break; sleep 1; done

VUS=20 DURATION=20s k6 run -q perf/k6/journey.js >/dev/null 2>&1 || true
VUS=${VUS:-50} DURATION=${DURATION:-2m} k6 run -q --summary-export "perf/results/$name.json" "$SCRIPT" \
  > "perf/results/$name.txt" 2>&1 || true

python3 perf/report.py "perf/results/$name.json"
