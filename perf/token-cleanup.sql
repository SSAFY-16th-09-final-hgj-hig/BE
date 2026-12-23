-- 만료 토큰 정리 비용 측정. 정리 작업과 같은 방식(1000건씩 나눠 DELETE)을 프로시저로 돌린다.
-- 측정 후 rt_snapshot 으로 되돌려 같은 데이터로 다시 잴 수 있다:
--   truncate refresh_token; insert into refresh_token select * from rt_snapshot;
drop procedure if exists perf_cleanup;
delimiter //
create procedure perf_cleanup(in batch int)
begin
  declare n int default 1;
  declare batches int default 0;
  declare total int default 0;
  declare t0 datetime(6);
  declare b0 datetime(6);
  declare worst bigint default 0;
  set t0 = now(6);
  while n > 0 do
    set b0 = now(6);
    delete from refresh_token where expires_at < now() limit batch;
    set n = row_count();
    set total = total + n;
    set batches = batches + 1;
    set worst = greatest(worst, timestampdiff(microsecond, b0, now(6)));
  end while;
  select total as deleted, batches, timestampdiff(microsecond, t0, now(6)) / 1000 as total_ms,
         worst / 1000 as worst_batch_ms;
end //
delimiter ;

explain delete from refresh_token where expires_at < now() limit 1000;
call perf_cleanup(1000);
-- 만료 토큰이 없을 때 (매일 돌 때 마지막 배치) 한 번의 DELETE 가 읽는 양
explain analyze select token_id from refresh_token where expires_at < now() limit 1000;
select count(*) remaining from refresh_token;
analyze table refresh_token;
select round(data_length/1024/1024,1) data_mb, round(index_length/1024/1024,1) index_mb, round(data_free/1024/1024,1) free_mb
from information_schema.tables where table_schema = 'segwanbiseo_perf' and table_name = 'refresh_token';
