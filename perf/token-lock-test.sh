#!/bin/bash
# 정리 DELETE 가 도는 동안(트랜잭션 3초 유지) 다른 요청의 토큰 폐기(UPDATE)·발급(INSERT)이 얼마나 기다리는지 잰다.
set -euo pipefail
cd "$(dirname "$0")/.."
live=$(perf/sql.sh "select max(token_id) from refresh_token where expires_at > now() + interval 1 day" | sed -n 4p | tr -d '| ')
perf/sql.sh "begin; delete from refresh_token where expires_at < now() limit 1000; do sleep(3); commit;" > /dev/null &
sleep 0.5
perf/sql.sh "
set @t = now(6); update refresh_token set revoked = revoked where token_id = $live;
select 'logout(UPDATE)' as request, timestampdiff(microsecond, @t, now(6)) / 1000 as wait_ms;
set @t = now(6);
insert into refresh_token (revoked, created_at, expires_at, member_id, device_info, token_hash)
values (0, now(6), now(6) + interval 14 day, 1, 'lock-test', sha2(concat('lock-', rand()), 256));
select 'login(INSERT)' as request, timestampdiff(microsecond, @t, now(6)) / 1000 as wait_ms;"
wait
