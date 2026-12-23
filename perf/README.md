# 백엔드 성능 측정과 개선

조회 API에 부하를 걸어 병목을 찾고, 같은 조건으로 다시 재서 개선 효과를 확인했다.

## 결과 요약 (50 VU, 2분)

| | 개선 전 | 개선 후 | 변화 |
|---|---|---|---|
| 처리량 | 674 req/s | 2,187 req/s | **+225%** |
| 전체 p95 | 109.0ms | 37.2ms | **-66%** |
| 세액 API p95 (tax-estimate) | 122.4ms | 38.9ms | -68% |
| 세액 API 1회 쿼리 수 | 90 | 10 | -89% |
| 여행 목록 1회 쿼리 수 (10건) | 13 | 4 | -69% |
| 실패율 | 0% | 0% | |

| 단계 | 처리량 | 전체 p95 | 세액 API 쿼리 수 |
|---|---|---|---|
| 0. 개선 전 | 674 req/s | 109.0ms | 90 |
| 1. 정책 규칙 하위 표 batch fetch | 1,373 req/s | 56.9ms | 25 |
| 2. 여행 목록 방문 국가 IN 조회 | 1,509 req/s | 51.4ms | 25 |
| 3. 세액 계산용 정책 캐시 | 2,187 req/s | 37.2ms | 10 |

API별 수치는 `perf/results/*.json` 에 있고 `python3 perf/report.py <전> <후>` 로 비교한다.

## 측정 환경

- MacBook (Apple Silicon, 10코어), 서버·MySQL 8.4(Docker)·k6 를 한 대에서 실행
- 서버: `java -jar` (JDK 21, `-Xmx1g`), HikariCP 기본값(10개), SQL 로그 끔
- 데이터: 회원 1만, 여행 10만, 구매 품목 200만, 영수증 20만, 방문 국가 13만 (`perf/seed.sql`)
- 시나리오: 로그인한 사용자가 여행 목록 → 상세 → 품목 → 면세 한도 → 예상 세액 → 분배 → 영수증 → 환율을 반복 (`perf/k6/journey.js`)
- 매 측정 전에 서버를 다시 띄우고 20 VU 20초로 예열한 뒤 50 VU 2분을 잰다 (`perf/measure.sh`)

운영 서버가 아니라 로컬에서 쟀으므로 절대값은 운영과 다르다. 같은 조건에서 전후를 비교한 상대 변화가 의미 있는 값이다.

## 찾은 병목과 개선

### 1. 정책 규칙 하위 표 N+1 (세액 API 쿼리 90 → 25)

세액 계산 API를 한 번 호출하면 쿼리가 90개 나갔다. 정책 규칙을 엔진 입력으로 바꾸면서 규칙마다 하위 표를 따로 조회했다.

| 표 | 쿼리 수 |
|---|---|
| tax_rule_step_tier (세율 구간) | 41 |
| allowance_limit_equivalence | 10 |
| allowance_limit | 9 |
| allowance_rule_condition | 9 |

`hibernate.default_batch_fetch_size: 100` 으로 지연 로딩 컬렉션을 부모 100개씩 `IN` 으로 묶어 조회하게 했다. 표마다 1번씩만 조회한다.

세액 API만 빨라진 게 아니라 모든 API의 응답 시간이 약 40% 줄었다. 세액 API가 쿼리 90개를 도는 동안 DB 커넥션(기본 10개)을 오래 잡고 있어서, 다른 API도 커넥션을 기다리며 밀려 있었기 때문이다.

### 2. 여행 목록 방문 국가 N+1 (쿼리 13 → 4)

여행 목록 한 페이지(10건)를 만들 때 여행마다 방문 국가를 따로 조회했다. 페이지의 여행 ID로 `IN` 조회를 한 번 하고 여행별로 나누도록 바꿨다.

### 3. 세액 계산용 정책 캐시 (세액 API 쿼리 25 → 10)

남은 25개 중 15개는 관할, 카테고리별 지원 수준, 정책 버전과 규칙 표처럼 **요청마다 같은 값**이었다. 정책은 관리자 승인이나 시드 등록으로만 바뀐다.

- 입국 국가별로 관할·지원 수준·승인된 버전 전체를 불변 값으로 만들어 메모리에 둔다. 기준일에 맞는 버전은 메모리에서 고른다.
- 정책 승인·반려·만료, 출처 추가, 시드 등록이 **커밋된 뒤** 캐시를 비운다 (`@TransactionalEventListener(AFTER_COMMIT)`).
- 캐시를 채우는 도중에 정책이 바뀌면 그 결과는 넣지 않는다 (세대 번호 비교).
- 엔티티는 캐시에 넣지 않는다. 트랜잭션 밖에서 지연 로딩하면 실패하기 때문이다.
- 서버 한 대 기준이다. 여러 대로 늘리면 Redis 같은 공유 캐시나 변경 알림이 필요하다.

## 남은 후보

- 모든 요청이 JWT 필터에서 회원 상태를 DB로 확인한다 (요청당 1쿼리). 탈퇴 즉시 차단을 위한 것이라 캐시하면 차단이 늦어진다.
- 지금은 간단한 API(환율, 쿼리 2개)도 p95가 35ms 안팎이다. 서버·DB·k6 가 한 대의 CPU를 나눠 써서 생기는 대기로 보인다. 더 줄이려면 부하 발생기를 분리해서 다시 재야 한다.
- 데이터 분포상 회원당 여행이 10개라 `trip(member_id)` FK 인덱스로 충분했다. 회원당 여행이 수백 개로 늘면 `(member_id, deleted_at, departure_date)` 복합 인덱스를 검토한다.

## 다시 재는 방법

```bash
# 1. 측정용 DB 만들기 (로컬 MySQL 컨테이너, 루트 비밀번호는 BE/.env)
docker exec -i -e MYSQL_PWD=<root> segwanbiseo-mysql mysql -uroot -e "create database segwanbiseo_perf character set utf8mb4 collate utf8mb4_unicode_ci"
docker exec -i -e MYSQL_PWD=<root> segwanbiseo-mysql mysql -uroot segwanbiseo_perf < docs/db/schema.sql

# 2. 서버를 한 번 띄워 정책 시드를 넣고, 회원 1명을 가입시킨 뒤 더미 데이터 넣기
perf/run-app.sh   # 다른 터미널
curl -X POST localhost:8081/api/v1/auth/signup -H 'Content-Type: application/json' \
  -d '{"email":"perf0@test.local","password":"Perf1234!","passwordConfirm":"Perf1234!","nickname":"perf0","residenceCountry":"KR","preferredCurrency":"KRW"}'
docker exec -i -e MYSQL_PWD=<root> segwanbiseo-mysql mysql --default-character-set=utf8mb4 -uroot segwanbiseo_perf < perf/seed.sql

# 3. 측정
./gradlew bootJar -x test
perf/measure.sh 04-something
python3 perf/report.py perf/results/03-policy-cache.json perf/results/04-something.json

# API별 쿼리 수 (SQL 로그를 켠 서버에서)
STATS=1 perf/run-app.sh
perf/count-queries.sh
```
