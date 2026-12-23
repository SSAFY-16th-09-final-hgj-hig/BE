-- 실험 D: 90일 동안 운영한 것처럼 토큰 100만 건을 넣는다 (유효기간 14일 -> 약 84%가 만료).
-- 3개 중 1개는 폐기된 토큰. 넣은 뒤 rt_snapshot 으로 복사해 두고 측정마다 되돌린다.
set session cte_max_recursion_depth = 2000000;
insert into refresh_token (revoked, created_at, expires_at, member_id, device_info, token_hash)
with recursive seq(n) as (select 1 union all select n + 1 from seq where n < 1000000)
select n % 3 = 0,
       now(6) - interval (90 * 86400 * (1000000 - n) / 1000000) second,
       now(6) - interval (90 * 86400 * (1000000 - n) / 1000000) second + interval 14 day,
       1 + (n % 10000), 'k6', sha2(concat('acc-', n), 256)
from seq;
drop table if exists rt_snapshot;
create table rt_snapshot as select * from refresh_token;
