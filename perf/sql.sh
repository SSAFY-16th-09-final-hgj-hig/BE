#!/bin/bash
# 측정용 DB(segwanbiseo_perf)에 SQL 을 실행한다. 비밀번호는 ../BE/.env 에서 읽는다.
#   perf/sql.sh "select count(*) from refresh_token"
#   perf/sql.sh < perf/token-cleanup.sql
set -euo pipefail
cd "$(dirname "$0")/.."
pw=$(grep '^DB_ROOT_PASSWORD=' ../BE/.env | cut -d= -f2-)
if [ $# -gt 0 ]; then set -- -e "$1"; fi   # 인자가 없으면 표준 입력의 SQL 파일을 실행
docker exec -i -e MYSQL_PWD="$pw" segwanbiseo-mysql mysql --default-character-set=utf8mb4 -uroot -t segwanbiseo_perf "$@"
