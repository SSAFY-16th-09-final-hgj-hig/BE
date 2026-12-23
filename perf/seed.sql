-- 성능 측정용 더미 데이터 (DB: segwanbiseo_perf)
-- 규모: 회원 10,000 / 수취자 30,000 / 여행 100,000 / 방문국가 ~133,000 / 여행자 조건 50,000
--       구매 품목 2,000,000 / 영수증 200,000 / 환율(KCS 주간) 5통화 x 52주
-- 회원 1 은 회원가입 API 로 만든 계정이고, 나머지 회원은 그 비밀번호 해시를 그대로 쓴다 (비밀번호 Perf1234!).
-- 로그인 이메일: perf{member_id}@test.local

set session cte_max_recursion_depth = 1000000;
set foreign_key_checks = 0;
set unique_checks = 0;

-- 0..999,999 숫자 테이블
drop table if exists perf_seq;
create table perf_seq (n int primary key) engine=InnoDB;
insert into perf_seq (n)
with recursive d as (select 0 n union all select n + 1 from d where n < 9)
select a.n + b.n * 10 + c.n * 100 + e.n * 1000 + f.n * 10000 + g.n * 100000
from d a, d b, d c, d e, d f, d g;

set @hash = (select password_hash from member where member_id = 1);
update member set email = 'perf1@test.local', nickname = 'perf1' where member_id = 1;

-- 회원
insert into member (member_id, nickname, email, password_hash, auth_provider, role, status,
                    residence_country, preferred_currency, created_at, updated_at)
select n + 1, concat('perf', n + 1), concat('perf', n + 1, '@test.local'), @hash, 'LOCAL', 'ROLE_USER', 'ACTIVE',
       'KR', 'KRW', now(6), now(6)
from perf_seq where n between 1 and 9999;

-- 수취자: 회원마다 본인 1 + 가족 2. id = 3m-2 (본인), 3m-1, 3m
insert into recipient (recipient_id, member_id, name, is_self, created_at, updated_at)
select 3 * m.member_id - 2 + r.n, m.member_id,
       case r.n when 0 then m.nickname when 1 then '엄마' else '친구' end,
       r.n = 0, now(6), now(6)
from member m join perf_seq r on r.n < 3;

-- 여행: 회원마다 10개. 출발일은 2026-05-01 ~ 2026-12-06 에 흩어지고 5%는 삭제됨
insert into trip (trip_id, member_id, title, departure_date, return_date, memo, created_at, updated_at, deleted_at)
select n + 1, floor(n / 10) + 1, concat('여행 ', n + 1),
       date_add('2026-05-01', interval ((n + 1) * 37) % 220 day),
       date_add('2026-05-01', interval ((n + 1) * 37) % 220 + 3 + (n + 1) % 8 day),
       null, now(6), now(6),
       if((n + 1) % 20 = 0, now(6), null)
from perf_seq where n < 100000;

-- 방문 국가: 여행마다 1개, 3개 중 1개는 2개국
insert into trip_country (trip_id, country_code, country_name)
select t.trip_id, elt(t.trip_id % 5 + 1, 'JP', 'US', 'FR', 'VN', 'TH'),
       elt(t.trip_id % 5 + 1, '일본', '미국', '프랑스', '베트남', '태국')
from trip t;
insert into trip_country (trip_id, country_code, country_name)
select t.trip_id, elt((t.trip_id + 1) % 5 + 1, 'JP', 'US', 'FR', 'VN', 'TH'),
       elt((t.trip_id + 1) % 5 + 1, '일본', '미국', '프랑스', '베트남', '태국')
from trip t where t.trip_id % 3 = 0;

-- 여행자 조건: 절반만 저장 (나머지는 기본값으로 계산)
insert into trip_traveler (trip_id, entry_country, departure_country, residence_country, created_at, updated_at)
select t.trip_id, 'KR', elt(t.trip_id % 5 + 1, 'JP', 'US', 'FR', 'VN', 'TH'), 'KR', now(6), now(6)
from trip t where t.trip_id % 2 = 0;

-- 영수증: 여행마다 2개
insert into receipt (receipt_id, trip_id, status, retry_count, file_size, content_type, original_filename, s3_key,
                     store_name, detected_currency, payment_date, created_at, updated_at)
select n + 1, floor(n / 2) + 1, 'CONFIRMED', 0, 204800, 'image/jpeg', concat('receipt-', n + 1, '.jpg'),
       concat('perf/receipt-', n + 1, '.jpg'), '면세점', 'USD', '2026-06-01', now(6), now(6)
from perf_seq where n < 200000;

-- 구매 품목: 여행마다 20개 (2,000,000). 10% 주류, 5% 향수, 5% 담배, 나머지 일반. 품목 20개 중 1개는 삭제됨
-- 통화는 방문 국가 통화 (8개 중 1개는 원화)
insert into purchase_item (item_id, trip_id, recipient_id, receipt_id, item_name, category, subcategory, tax_class,
                           purchase_channel, currency, unit_price, quantity, volume_ml, mass_gram, pieces_per_unit,
                           alcohol_percent, domestic_product, purchase_date, created_at, updated_at, deleted_at)
select x.item_id, x.trip_id, 3 * x.member_id - 2 + x.j % 3, null,
       concat('품목 ', x.item_id),
       case when x.j in (0, 1) then 'LIQUOR' when x.j = 2 then 'PERFUME' when x.j = 3 then 'TOBACCO' else 'GENERAL' end,
       case when x.j in (0, 1) then 'WHISKY' when x.j = 3 then 'CIGARETTE' else null end,
       case when x.j >= 4 then elt(x.j % 4 + 1, 'GENERAL', 'CLOTHING', 'BAG', 'WATCH') else null end,
       elt(x.j % 3 + 1, 'DUTY_FREE', 'LOCAL', 'ARRIVAL_DUTY_FREE'),
       x.currency,
       round(case x.currency when 'KRW' then 30000 + x.item_id % 300000
                             when 'JPY' then 3000 + x.item_id % 30000
                             when 'VND' then 500000 + x.item_id % 5000000
                             when 'THB' then 800 + x.item_id % 8000
                             else 20 + x.item_id % 400 end, 2),
       1 + x.j % 2,
       case when x.j in (0, 1) then 700 when x.j = 2 then 50 else null end,
       null,
       case when x.j = 3 then 20 else null end,
       case when x.j in (0, 1) then 40 else null end,
       false, '2026-06-01', now(6), now(6),
       if(x.j = 19, now(6), null)
from (
    select n + 1 item_id, floor(n / 20) + 1 trip_id, floor(n / 200) + 1 member_id, n % 20 j,
           if(n % 8 = 7, 'KRW', elt((floor(n / 20) + 1) % 5 + 1, 'JPY', 'USD', 'EUR', 'VND', 'THB')) currency
    from perf_seq
) x;
insert into purchase_item (item_id, trip_id, recipient_id, receipt_id, item_name, category, subcategory, tax_class,
                           purchase_channel, currency, unit_price, quantity, volume_ml, mass_gram, pieces_per_unit,
                           alcohol_percent, domestic_product, purchase_date, created_at, updated_at, deleted_at)
select x.item_id, x.trip_id, 3 * x.member_id - 2 + x.j % 3, null,
       concat('품목 ', x.item_id),
       case when x.j in (0, 1) then 'LIQUOR' when x.j = 2 then 'PERFUME' when x.j = 3 then 'TOBACCO' else 'GENERAL' end,
       case when x.j in (0, 1) then 'WHISKY' when x.j = 3 then 'CIGARETTE' else null end,
       case when x.j >= 4 then elt(x.j % 4 + 1, 'GENERAL', 'CLOTHING', 'BAG', 'WATCH') else null end,
       elt(x.j % 3 + 1, 'DUTY_FREE', 'LOCAL', 'ARRIVAL_DUTY_FREE'),
       x.currency,
       round(case x.currency when 'KRW' then 30000 + x.item_id % 300000
                             when 'JPY' then 3000 + x.item_id % 30000
                             when 'VND' then 500000 + x.item_id % 5000000
                             when 'THB' then 800 + x.item_id % 8000
                             else 20 + x.item_id % 400 end, 2),
       1 + x.j % 2,
       case when x.j in (0, 1) then 700 when x.j = 2 then 50 else null end,
       null,
       case when x.j = 3 then 20 else null end,
       case when x.j in (0, 1) then 40 else null end,
       false, '2026-06-01', now(6), now(6),
       if(x.j = 19, now(6), null)
from (
    select n + 1000001 item_id, floor((n + 1000000) / 20) + 1 trip_id, floor((n + 1000000) / 200) + 1 member_id,
           (n + 1000000) % 20 j,
           if((n + 1000000) % 8 = 7, 'KRW', elt((floor((n + 1000000) / 20) + 1) % 5 + 1, 'JPY', 'USD', 'EUR', 'VND', 'THB')) currency
    from perf_seq
) x;

-- 환율: KCS 주간 (월요일 시작 7일), 2026-01-05 부터 52주, 통화당 원화 환율
insert into exchange_rate (source, base_currency, quote_currency, rate, valid_from, valid_to, fetched_at)
select 'KCS', c.cur, 'KRW',
       round(c.base * (1 + ((w.n * 7 + c.k) % 11 - 5) / 500), 8),
       date_add('2026-01-05', interval w.n week),
       date_add('2026-01-05', interval w.n * 7 + 6 day),
       now(6)
from perf_seq w
join (select 'USD' cur, 1380 base, 1 k union all select 'JPY', 9.2, 2 union all select 'EUR', 1500, 3
      union all select 'VND', 0.055, 4 union all select 'THB', 40, 5) c
where w.n < 52;

set foreign_key_checks = 1;
set unique_checks = 1;
drop table perf_seq;
analyze table member, recipient, trip, trip_country, trip_traveler, receipt, purchase_item, exchange_rate;
