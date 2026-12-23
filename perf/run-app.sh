#!/bin/bash
# 성능 측정용 백엔드 실행 (포트 8081, DB segwanbiseo_perf)
#   perf/run-app.sh            -> 측정 모드 (SQL 로그 끔)
#   POOL=5 perf/run-app.sh     -> DB 커넥션 풀 크기 지정 (운영은 5, 지정하지 않으면 HikariCP 기본값 10)
#   STATS=1 perf/run-app.sh    -> 분석 모드 (실행된 SQL 을 로그로 남겨 요청별 쿼리 수를 센다)
set -euo pipefail
cd "$(dirname "$0")/.."
set -a; . ../BE/.env; set +a
export JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home
export DB_NAME=segwanbiseo_perf
export JWT_SECRET="${JWT_SECRET:-$(openssl rand -base64 48)}"
export EXCHANGE_COLLECT_ENABLED=false
export RAG_ENABLED=false
sql_level=warn
[ "${STATS:-0}" = 1 ] && sql_level=debug
opts=(--server.port=8081 --logging.level.org.hibernate.SQL=$sql_level --spring.jpa.properties.hibernate.format_sql=false)
[ -n "${POOL:-}" ] && opts+=(--spring.datasource.hikari.maximum-pool-size=$POOL)
[ -n "${TOKEN_CLEANUP_CRON:-}" ] && opts+=("--auth.token-cleanup.cron=$TOKEN_CLEANUP_CRON")  # 정리 작업을 바로 돌려 볼 때
exec "$JAVA_HOME/bin/java" -Xms512m -Xmx1g -jar build/libs/segwanbiseo-server-0.0.1-SNAPSHOT.jar "${opts[@]}"
