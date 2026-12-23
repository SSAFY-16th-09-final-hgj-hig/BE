# 세관비서 Server

**세관비서**의 백엔드 서버입니다. (SSAFY 16기 관통 프로젝트)

## 기술 스택

- Java 21
- Spring Boot 4.1
- Spring MVC, Spring Data JPA, Bean Validation
- MySQL 8.4 (테스트: H2)
- Spring AI 2.0, PostgreSQL + PGVector (규정 검색 RAG, 선택)
- SpringDoc OpenAPI (Swagger UI)
- Gradle

## 로컬 실행

### 1. 환경 변수 준비

```bash
cp .env.example .env
```

`.env`에서 아래 값을 로컬 환경에 맞게 채웁니다. `.env`는 커밋하지 않습니다.

- `DB_PASSWORD`, `DB_ROOT_PASSWORD`: 로컬 MySQL 비밀번호
- `JWT_SECRET`: JWT 서명 키 (Base64, 32바이트 이상). 비어 있으면 서버가 시작되지 않습니다.
    - Mac: `openssl rand -base64 32`
    - Windows(cmd): `"C:\Program Files\Git\usr\bin\openssl.exe" rand -base64 32`
- `KCS_SERVICE_KEY`: 관세청 과세환율 수집용 공공데이터포털 인증키 (선택). [관세청_관세환율정보(GW)](https://www.data.go.kr/data/15101230/openapi.do)에서 활용신청 후 **Decoding** 키를 넣습니다. 비어 있으면 환율 수집을 건너뜁니다.
- `KAKAO_CLIENT_ID`, `KAKAO_CLIENT_SECRET`: 카카오 로그인용 REST API 키와 클라이언트 시크릿 (선택). [카카오디벨로퍼스](https://developers.kakao.com/console/app)의 [앱] > [플랫폼 키] > [REST API 키]에서 확인하고, 리다이렉트 URI에 `http://localhost:8080/api/v1/auth/kakao/callback`을 등록합니다. 비어 있으면 카카오 로그인만 사용할 수 없습니다.

### 2. MySQL 실행

```bash
docker compose -f docker-compose.local.yml --env-file .env up -d
```

### 3. 애플리케이션 실행

```bash
./gradlew bootRun
```

기본 프로필은 `local`이며, 루트의 `.env`를 자동으로 읽습니다.

### 4. (선택) 규정 검색 RAG 켜기

RAG는 기본으로 꺼져 있어, 쓰지 않으면 아래 설정과 PGVector 없이도 서버가 실행됩니다.

1. `.env`에 `RAG_ENABLED=true`, `PGVECTOR_PASSWORD`(로컬용으로 새로 정함), `GMS_API_KEY`(SSAFY GMS 키)를 채웁니다.
2. PGVector를 실행합니다.

    ```bash
    docker compose -f docker-compose.local.yml --env-file .env --profile rag up -d
    ```

3. 서버를 실행하면 `src/main/resources/rag/regulations`의 규정 문서 중 바뀐 것만 색인합니다.

AI 질의(`POST /api/v1/ai/chat`)도 RAG를 켜야 동작하며, 꺼져 있으면 `503`을 반환합니다. 하루 질문 한도와 모델은 `.env`의 `AI_CHAT_DAILY_LIMIT`, `AI_CHAT_MODEL`로 바꿀 수 있습니다.

## 테스트

```bash
./gradlew test
```

테스트는 `test` 프로필과 H2 인메모리 DB(MySQL 모드)로 실행되므로 MySQL 없이 돌아갑니다. RAG 통합 테스트는 Docker가 켜져 있을 때만 PGVector 컨테이너로 실행되고, 꺼져 있으면 건너뜁니다.

규정 문서나 청크 설정을 바꿨을 때는 실제 임베딩 API로 검색 품질을 측정합니다. (RAG를 켠 `.env`와 PGVector 필요)

```bash
./gradlew ragEval
```

## API 문서

로컬 서버 실행 후 아래 주소에서 확인할 수 있습니다.

- Swagger UI: `http://localhost:8080/swagger-ui.html`
- OpenAPI JSON: `http://localhost:8080/v3/api-docs`
- Health Check: `http://localhost:8080/api/v1/health` (서버 상태), `http://localhost:8080/actuator/health` (DB 연결 포함)

컨트롤러에는 `@Tag`, `@Operation`을 붙여 문서를 작성합니다. 로그인이 필요한 API는 Swagger에서 로그인 API를 먼저 실행하면 인증 쿠키가 저장되어 바로 테스트할 수 있습니다.

## 프로젝트 구조

```text
src/main/java/com/segwanbiseo/server
├── domain/                     # 비즈니스 도메인
│   └── {도메인명}/
│       ├── controller/
│       ├── service/
│       ├── repository/
│       ├── entity/
│       ├── dto/
│       │   ├── request/
│       │   └── response/
│       └── exception/          # {Domain}ErrorCode
└── global/                     # 도메인 공통
    ├── common/
    │   ├── entity/             # BaseTimeEntity, BaseEntity(soft delete)
    │   └── response/           # ApiResponse, PageResponse
    ├── config/                 # SwaggerConfig, JpaAuditingConfig
    ├── exception/              # BaseErrorCode, ErrorCode, GeneralException, GlobalExceptionHandler
    ├── health/                 # 헬스 체크 API
    └── logging/                # RequestTraceFilter (요청별 traceId)
```

## 도메인 구현 예시 (게시판)

`domain/board`는 팀원들이 구조를 참고할 수 있도록 만든 **CRUD 예시**입니다. 새 도메인은 이 구조를 복사해서 시작하면 됩니다.

```text
domain/board
├── controller/BoardController.java      # 요청/응답만 담당. @Valid 검증 후 서비스 호출, ApiResponse 로 감싸서 반환
├── service/
│   ├── BoardService.java                # 서비스 인터페이스
│   └── BoardServiceImpl.java            # 비즈니스 로직 + 트랜잭션 (@Transactional(readOnly = true) 기본)
├── repository/BoardRepository.java      # JpaRepository + 쿼리 메서드
├── entity/Board.java                    # JPA 엔티티. BaseEntity 상속(생성/수정 시각, soft delete)
├── dto/
│   ├── request/                         # BoardCreateRequest, BoardUpdateRequest (record + Bean Validation + @Schema)
│   └── response/                        # BoardIdResponse, BoardDetailResponse, BoardSummaryResponse
├── mapper/BoardMapper.java              # DTO <-> Entity 변환 (@Component)
└── exception/BoardErrorCode.java        # 도메인 에러 코드 (BaseErrorCode 구현)
```

| Method | URL | 설명 |
| --- | --- | --- |
| `POST` | `/api/v1/boards` | 게시글 작성 |
| `GET` | `/api/v1/boards?page=0&size=10` | 목록 조회 (최신순 페이징, `PageResponse`) |
| `GET` | `/api/v1/boards/{boardId}` | 상세 조회 (조회수 +1) |
| `PATCH` | `/api/v1/boards/{boardId}` | 수정 (보낸 필드만 변경) |
| `DELETE` | `/api/v1/boards/{boardId}` | 삭제 (soft delete) |

요청 흐름: `Controller` → `Service` → `Repository` → DB, 응답은 `Entity` → `Mapper` → `Response DTO` → `ApiResponse`

구현 규칙

- **Controller**: 비즈니스 로직을 두지 않습니다. 요청 DTO에 `@Valid`를 붙이고, 반환은 항상 `ApiResponse.success(...)`로 감쌉니다.
- **Service**: 클래스에 `@Transactional(readOnly = true)`를 두고, 데이터를 바꾸는 메서드에만 `@Transactional`을 붙입니다. 조회 실패는 `GeneralException(도메인ErrorCode)`로 던집니다.
- **Entity**: setter를 열지 않고 `update()`, `delete()`처럼 의미 있는 메서드로 값을 바꿉니다. 트랜잭션 안에서 바꾸면 더티 체킹으로 UPDATE가 나가므로 `save()`를 다시 호출하지 않습니다. 기본 생성자는 `protected`, 생성은 `@Builder`로 합니다.
- **DTO**: `record`로 만들고, 요청 DTO에는 Bean Validation, 응답 DTO에는 `@Schema`로 Swagger 설명을 붙입니다. 엔티티를 그대로 응답으로 내보내지 않습니다.
- **Mapper**: DTO ↔ Entity 변환은 매퍼에 모아 서비스 코드를 짧게 유지합니다.
- **페이징**: `Page`를 그대로 반환하지 않고 `PageResponse.of(page, mapper::toXxx)`로 변환합니다.

## 공통 응답 형식

모든 API는 `ApiResponse<T>`로 감싸서 반환합니다. `result`가 `null`이면 응답에서 생략됩니다.

```json
{
  "isSuccess": true,
  "code": "COMMON_200",
  "message": "요청에 성공했습니다.",
  "result": { }
}
```

실패 응답 예시 (요청 값 검증 실패):

```json
{
  "isSuccess": false,
  "code": "COMMON_400_1",
  "message": "입력값이 올바르지 않습니다.",
  "result": [
    { "field": "name", "message": "이름은 필수입니다." }
  ]
}
```

```java
@GetMapping("/{id}")
public ApiResponse<MemberResponse> getMember(@PathVariable Long id) {
    return ApiResponse.success(memberService.getMember(id));
}

@DeleteMapping("/{id}")
public ApiResponse<Void> deleteMember(@PathVariable Long id) {
    memberService.delete(id);
    return ApiResponse.success();
}
```

| 메서드 | 용도 |
| --- | --- |
| `ApiResponse.success(result)` | 성공 + 데이터 |
| `ApiResponse.success(message, result)` | 성공 메시지를 바꿀 때 |
| `ApiResponse.success()` | 반환 데이터가 없을 때 |
| `ApiResponse.failure(errorCode)` / `failure(errorCode, result)` | 실패 (보통 핸들러가 생성하므로 직접 쓸 일은 적음) |

## 예외 처리

비즈니스 예외는 `GeneralException`에 에러 코드를 담아 던지면 `GlobalExceptionHandler`가 공통 응답으로 변환합니다.

- 공통 에러: `global/exception/ErrorCode` (`COMMON_xxx`)
- 도메인 에러: `domain/{도메인}/exception/{Domain}ErrorCode`에서 `BaseErrorCode`를 구현

```java
@Getter
@RequiredArgsConstructor
public enum MemberErrorCode implements BaseErrorCode {
    MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "MEMBER_404", "회원을 찾을 수 없습니다."),
    DUPLICATED_EMAIL(HttpStatus.CONFLICT, "MEMBER_409", "이미 사용 중인 이메일입니다.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}

// 사용
throw new GeneralException(MemberErrorCode.MEMBER_NOT_FOUND);
```

에러 코드는 `{도메인}_{HTTP 상태}` 형식을 쓰고, 같은 상태가 여러 개면 `_1`, `_2`를 붙입니다. (예: `MEMBER_400`, `MEMBER_400_1`)

`GlobalExceptionHandler`는 `ResponseEntityExceptionHandler`를 상속하므로 Spring MVC 표준 예외가 모두 올바른 HTTP 상태로 처리되고, 본문은 전부 `ApiResponse`로 통일됩니다.

| 예외 | 코드 | 상태 |
| --- | --- | --- |
| `GeneralException` | 에러 코드에 정의된 값 | 에러 코드에 정의된 값 |
| `MethodArgumentNotValidException` (`@Valid @RequestBody`) | `COMMON_400_1` (+ 필드별 에러 목록) | 400 |
| `HandlerMethodValidationException` (`@RequestParam @Min` 등) | `COMMON_400_1` (+ 필드별 에러 목록) | 400 |
| `ConstraintViolationException` (`@Validated` 클래스) | `COMMON_400_1` (+ 필드별 에러 목록) | 400 |
| `HttpMessageNotReadableException` (JSON 파싱 실패) | `COMMON_400_2` | 400 |
| `MissingServletRequestParameterException`, `MissingServletRequestPartException` | `COMMON_400_3` | 400 |
| `TypeMismatchException` (`MethodArgumentTypeMismatchException`) | `COMMON_400_4` | 400 |
| `NoResourceFoundException` | `COMMON_404` | 404 |
| `HttpRequestMethodNotSupportedException` | `COMMON_405` | 405 |
| `HttpMediaTypeNotAcceptableException` | `COMMON_406` | 406 |
| `DataIntegrityViolationException` | `COMMON_409` | 409 |
| `MaxUploadSizeExceededException` | `COMMON_413` | 413 |
| `HttpMediaTypeNotSupportedException` | `COMMON_415` | 415 |
| 그 외 Spring MVC 표준 예외 | 상태에 맞는 `COMMON_xxx` | Spring 기본 상태 |
| 그 외 `Exception` | `COMMON_500` | 500 |

## 환경별 프로필

| 프로필 | 데이터베이스 | JPA DDL |
| --- | --- | --- |
| `local` | MySQL (docker compose) | update |
| `test` | H2 (MySQL 모드) | create-drop |
| `prod` | MySQL | validate |

운영 환경에서는 `SPRING_PROFILES_ACTIVE=prod`, `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `CORS_ALLOWED_ORIGINS`(FE 주소), `FRONTEND_URL`(카카오 로그인 후 이동할 FE 주소 1개, 끝에 `/` 없이), `KCS_SERVICE_KEY`를 주입합니다. 카카오 로그인을 사용하려면 `KAKAO_CLIENT_ID`, `KAKAO_CLIENT_SECRET`, `KAKAO_REDIRECT_URI`(`https://{BE 주소}/api/v1/auth/kakao/callback`)도 주입하고, 같은 콜백 주소를 카카오 앱에 등록합니다.

운영은 테이블을 자동으로 만들지 않으며, 엔티티와 다르면 서버가 켜지지 않습니다.

- **처음 배포할 때**: 빈 데이터베이스에 [`docs/db/schema.sql`](docs/db/schema.sql)을 한 번 실행한 뒤 서버를 켭니다. 한국 면세 정책과 환율은 서버가 켜진 뒤 자동으로 등록됩니다.
- **엔티티를 바꿀 때**: `docs/db/schema.sql`도 함께 고칩니다. 다르면 `MySqlSchemaTest`가 실패하며, 테스트가 만든 `build/schema/mysql-create.sql`을 보고 맞추면 됩니다.
- **첫 배포 이후**: 이미 있는 DB에 실행할 `ALTER` SQL을 PR 본문에 적고, 배포 전에 실행합니다.

### 자동 배포

`develop`에 머지하면 GitHub Actions(`.github/workflows/backend-cd.yaml`)가 운영 서버까지 배포합니다.

1. 테스트·`bootJar` 빌드 → Docker Hub에 이미지 push (`latest`, `sha-<커밋>`)
2. 웹 서버에 SSH로 `deploy sha256:<digest>` 실행 → 서버의 [`deploy/server/segwanbiseo-backend-deploy`](deploy/server/segwanbiseo-backend-deploy)가 처리
   - 방금 올린 이미지를 digest로 받아 백엔드만 재시작 (약 20초 API 중단)
   - 180초 안에 actuator health가 `UP`이 아니면 직전 이미지(`:rollback`)로 되돌리고 Actions를 실패로 표시
   - 성공하면 안 쓰는 이미지를 지움 (서버 디스크가 작음)
3. `https://segwanbiseo.kro.kr/api/v1/health` 확인

- **DB 스키마를 바꾸는 PR은** 머지 전에 운영 DB에 `ALTER`를 먼저 실행합니다. 운영은 `ddl-auto: validate`라 스키마가 다르면 새 버전이 켜지지 않고 자동으로 롤백됩니다.
- **Secrets**: `DOCKERHUB_USERNAME`, `DOCKERHUB_TOKEN`, `BE_DEPLOY_SSH_KEY`, `EC2_HOST`, `EC2_KNOWN_HOSTS`. `BE_DEPLOY_SSH_KEY`는 서버 `authorized_keys`에서 [`deploy/server/segwanbiseo-backend-deploy-ssh`](deploy/server/segwanbiseo-backend-deploy-ssh)만 실행하도록 묶인 전용 키입니다.
- **서버 스크립트를 고치면** `/usr/local/bin/`에 같은 이름으로 다시 설치합니다 (`sudo install -o root -g root -m 755 ...`).
- **수동 롤백**: 서버에서 `sudo docker tag hig26827463/segwanbiseo-backend:rollback hig26827463/segwanbiseo-backend:latest && sudo docker compose up -d backend`

정책 검증·승인 관리자 API(`/api/v1/admin/policies`)는 기본으로 꺼져 있습니다. 쓰려면 `POLICY_ADMIN_ENABLED=true`를 주입하고, 관리자로 쓸 회원의 `role`을 DB에서 `ROLE_ADMIN`으로 바꾼 뒤 다시 로그인합니다.

## 협업 규칙

### 브랜치 전략

| 브랜치 | 용도 |
| --- | --- |
| `main` | 배포(릴리스) 브랜치 |
| `develop` | 개발 통합 브랜치. 모든 작업 브랜치는 여기서 분기하고 여기로 PR |
| `<type>/#<이슈번호>-<작업-설명>` | 작업 브랜치 |

작업 브랜치 이름은 아래 형식을 따릅니다.

```text
<type>/#<issue-number>-<kebab-case-description>
```

예: `feat/#12-member-signup`, `fix/#31-login-token-expired`, `chore/#1-initial-setup`

### 커밋 메시지

```text
<type>: <변경 내용> (#<issue-number>)
```

예: `feat: 회원가입 API 구현 (#12)`

| type | 의미 |
| --- | --- |
| `feat` | 새로운 기능 |
| `fix` | 버그 수정 |
| `refactor` | 기능 변경 없는 코드 구조 개선 |
| `chore` | 빌드, 설정, 의존성 등 기타 작업 |
| `docs` | 문서 작성·수정 |
| `test` | 테스트 코드 |
| `style` | 포맷팅 등 동작에 영향 없는 변경 |
| `perf` | 성능 개선 |
| `ci` | CI/CD 설정 |
| `infra` | 인프라 구성 |

### 작업 흐름

1. 이슈를 생성합니다. (`.github/ISSUE_TEMPLATE`의 템플릿 사용)
2. `develop`에서 이슈 번호로 작업 브랜치를 만듭니다.
3. 커밋 메시지에 이슈 번호를 붙여 커밋합니다.
4. `develop`으로 PR을 올리고, 본문에 `Closes #이슈번호`를 적습니다.
5. 리뷰 승인 후 머지합니다.

### 작업 단위

- 하나의 이슈와 브랜치는 하나의 명확한 작업을 다룹니다.
- PR에는 관련 없는 변경을 섞지 않습니다.
- 기능 동작과 테스트 결과를 PR 본문에 기록합니다.

### 코드 스타일

- `.editorconfig`를 따릅니다. (UTF-8, LF, 들여쓰기 4칸 / yaml·json 2칸)
- 테스트 메서드 이름은 한글로 동작을 설명합니다. (예: `존재하지_않는_회원을_조회하면_예외가_발생한다`)

## 문서

- [여행자와 수취자](docs/traveler-and-recipient.md): 면세 한도 판정 기준(여행자)과 세액 분배 기준(수취자)의 차이, 엔진 입력 변환 규칙
