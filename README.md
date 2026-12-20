# bestpay-api

[![CI](https://github.com/bestpay-dev/bestpay-api/actions/workflows/ci.yml/badge.svg)](https://github.com/bestpay-dev/bestpay-api/actions/workflows/ci.yml)

BestPay 백엔드 (Spring Boot 4.1 · Java 21 · MySQL 8.4 · Flyway). 설계는 [bestpay-docs/DESIGN.md](https://github.com/bestpay-dev/bestpay-docs/blob/main/DESIGN.md) 참고.

## 로컬 실행

```bash
# 1. MySQL 실행 (호스트 포트 3307)
docker compose -f docker-compose.local.yml up -d --wait

# 2. 서버 실행 (기본 프로필: local, 시작 시 Flyway가 스키마 적용)
./gradlew bootRun

# 3. 확인
curl localhost:8080/actuator/health
```

- 포트를 바꾸려면 `MYSQL_PORT=3308` 을 두 명령 모두에 환경변수로 지정
- DB 초기화: `docker compose -f docker-compose.local.yml down -v`
- 카카오 로그인을 실제로 테스트하려면 `KAKAO_CLIENT_ID`(REST API 키) 환경변수 필요 (IntelliJ: Run Configuration → Environment variables)

## 인증 (카카오 로그인 + JWT)

```
프론트 ──① 카카오 인가 화면 이동 (https://kauth.kakao.com/oauth/authorize?client_id=...&redirect_uri=...&response_type=code)
      ←② redirect_uri 로 ?code=... 전달
      ──③ POST /api/v1/auth/kakao { code, redirectUri } ──▶ 서버가 카카오에서 토큰·회원정보 조회 → 가입/로그인
      ←④ { accessToken(30분), refreshToken(14일), newUser, phoneVerified }
```

| API | 설명 |
|---|---|
| `POST /api/v1/auth/kakao` | `{code, redirectUri}` → 토큰 발급. 첫 로그인이면 자동 가입 (`newUser: true`) |
| `POST /api/v1/auth/refresh` | `{refreshToken}` → 새 토큰 쌍. 기존 리프레시 토큰은 폐기(rotation) |
| `POST /api/v1/auth/logout` | `{refreshToken}` → 폐기 |
| `GET /api/v1/me` | 내 정보 (`Authorization: Bearer {accessToken}`) |

- 401 응답의 `error.code`가 **`TOKEN_EXPIRED`** 면 `/auth/refresh` 후 재요청, 그 외 401은 다시 로그인.
- 이미 폐기된 리프레시 토큰이 다시 오면 탈취로 보고 그 회원의 토큰을 **모두** 폐기한다.
- `redirectUri`는 `bestpay.kakao.allowed-redirect-uris`에 있는 값만 허용 (카카오 콘솔 등록값과 동일해야 함).
- 컨트롤러에서 로그인 사용자: `@AuthenticationPrincipal AuthUser authUser` → `authUser.userId()`
- 로그인 없이 허용: `/api/v1/auth/**`, Swagger(`/swagger-ui/**`, `/v3/api-docs/**`, local에서만 존재), GET `/api/v1/{categories,products,pickup-slots,store}/**`, `/webhooks/**`, `/actuator/health`
- `/api/v1/admin/**` 는 ADMIN, SUPER_ADMIN 만

## 상품 조회 (로그인 불필요)

| API | 설명 |
|---|---|
| `GET /api/v1/categories` | 보이는 카테고리 트리 (2단계) |
| `GET /api/v1/products` | 목록·검색. `categoryId`(상위면 하위 포함), `q`, `featured`, `sort`(`NEW`·`PRICE_ASC`·`PRICE_DESC`·`NAME`), `page`(0부터), `size`(≤100) |
| `GET /api/v1/products/{id}` | 상세: 옵션별 가격·재고 상태, 이미지 |

- 재고는 수량 대신 `AVAILABLE`·`LOW`(기준 이하)·`SOLD_OUT`만 보여준다. 상품 상태는 옵션 중 가장 좋은 상태.
- 검색: 2글자 이상은 MySQL FULLTEXT(ngram) 구문 검색, 1글자는 부분 일치.
- 판매 중(`ON_SALE`)이고 자신·상위 카테고리가 모두 보이는 상품만 노출.
- 로컬 프로필은 샘플 상품(`db/seed-local/R__local_seed.sql`, id 9000번대)을 넣는다. 테스트·운영에는 없음.

### 운영 환경변수

| 이름 | 설명 |
|---|---|
| `JWT_SECRET` | `openssl rand -base64 48` 로 생성. **로컬 키 재사용 금지** |
| `KAKAO_CLIENT_ID` / `KAKAO_CLIENT_SECRET` | 카카오 REST API 키 / Client Secret(사용 시) |
| `KAKAO_REDIRECT_URIS` | 허용 redirect URI (콤마 구분) |
| `CORS_ALLOWED_ORIGINS` | 프론트 도메인 (콤마 구분) |
| `IMAGE_BASE_URL` | 상품 이미지 도메인 (CloudFront) |

## Swagger UI (API 시험)

로컬 실행 후 http://localhost:8080/swagger-ui.html (OpenAPI JSON: `/v3/api-docs`).

로그인이 필요한 API 시험 순서:

1. **개발용 로그인** `POST /api/v1/dev/login` → Try it out → `{"role": "CUSTOMER"}` (사장님 권한은 `ADMIN`)
2. 응답의 `data.accessToken` 값을 복사
3. 화면 우측 상단 **Authorize** → 값을 붙여넣고 Authorize (Bearer 접두어는 자동으로 붙음, 새로고침해도 유지)
4. 이제 `GET /api/v1/me` 같은 인증 API를 호출할 수 있다

- Swagger UI와 개발용 로그인은 **`local` 프로필에서만** 존재한다. 운영 등 다른 프로필에서는 404 (테스트로 보장).
- 토큰 만료(30분) 시 `TOKEN_EXPIRED`가 나오면 1~3을 다시 하거나 `POST /api/v1/auth/refresh`를 쓴다.
- 새 컨트롤러를 만들면 `@Tag`(그룹)와 메서드마다 `@Operation(summary = "...")`를 붙인다. 로그인 없이 쓰는 API는 클래스에 `@SecurityRequirements`를 붙인다.

## 관리자 카테고리·상품·재고 API

모두 `ADMIN`/`SUPER_ADMIN` 토큰 필요. Swagger에서 개발용 로그인(`{"role":"ADMIN"}`) 토큰으로 시험한다.

| API | 설명 |
|---|---|
| `GET/POST /admin/categories`, `PUT/DELETE /admin/categories/{id}` | 카테고리 (2단계). 삭제는 비어 있을 때만, 그 외엔 `visible=false`로 숨김 |
| `GET /admin/products`, `GET /admin/products/{id}` | 숨김·단종 포함 목록(status·categoryId·q 필터)과 상세(정확한 재고 수량) |
| `POST /admin/products`, `PUT /admin/products/{id}` | 등록·수정(전체 교체). 옵션 `id` 있으면 수정, 없으면 추가, 빠지면 삭제 |
| `PATCH /admin/products/{id}/status` | 숨김·판매·단종 전환 |
| `DELETE /admin/products/{id}` | 삭제. 장바구니·주문에 쓰인 적 있으면 409 → 숨김 처리 |
| `GET /admin/products/barcode/{code}` | 바코드 스캔 → 맞은 옵션과 상품 |
| `PATCH /admin/inventories/{optionId}` | 수량·품절·소량 기준. `version`을 보내면 오래된 화면의 덮어쓰기를 409로 막음 |

- 옵션 없는 상품도 이름이 "기본"인 옵션 하나를 보낸다. 옵션의 `quantity`는 **새 옵션의 처음 재고**이고, 기존 옵션 재고는 `PATCH /admin/inventories`로만 바꾼다.
- 이미지는 S3 키 목록(`imageKeys`)으로 연결한다 (업로드는 #8). 수정 때 생략하면 유지, `[]`이면 모두 삭제.
- 409 코드: `DUPLICATE_CATEGORY`, `CATEGORY_NOT_EMPTY`, `DUPLICATE_BARCODE`, `PRODUCT_IN_USE`, `OPTION_IN_USE`, `CONCURRENT_MODIFICATION`

## 장바구니 API

로그인이 필요합니다. 모든 응답은 변경 후의 장바구니 전체입니다.

| 메서드 | 경로 | 설명 |
|---|---|---|
| GET | `/api/v1/cart` | 장바구니 조회 |
| POST | `/api/v1/cart/items` | 담기 `{ "optionId", "quantity" }`, 같은 옵션은 수량 합산 |
| PATCH | `/api/v1/cart/items/{id}` | 수량 변경 `{ "quantity" }` |
| DELETE | `/api/v1/cart/items/{id}` | 삭제 |

- 가격은 저장하지 않고 조회 시점의 상품 가격을 씁니다.
- 항목의 `status`는 `AVAILABLE` / `SOLD_OUT` / `NOT_ON_SALE`이며, 합계에는 `AVAILABLE`만 들어갑니다.
- 재고 수량은 고객에게 알리지 않으므로 담은 수량과 비교하지 않고, 품절만 막습니다. 최종 확인은 매장의 주문 수락 단계에서 합니다.
- 한 옵션은 99개까지 담을 수 있습니다.

## 매장 API

| 메서드 | 경로 | 설명 |
|---|---|---|
| GET | `/api/v1/store` | 매장 정보·위치·영업 상태 (로그인 불필요) |
| GET / PUT | `/api/v1/admin/settings` | 매장 정보, 영업시간, 휴무일, 픽업 규칙, 주문 일시중지 (관리자) |

- PUT은 전체 교체입니다. `businessHours`에서 빠졌거나 `null`인 요일은 휴무입니다.
- `open`은 영업시간 기준이고, 주문 일시중지는 `orderingPaused`로 따로 내려줍니다.
- 실제 매장 주소·좌표는 저장소에 두지 않고 관리자 API로 입력합니다. 로컬 시드에는 샘플 값이 들어갑니다.

## 픽업 시간 API

`GET /api/v1/pickup-slots?date=YYYY-MM-DD` (로그인 불필요, 생략하면 오늘, 오늘부터 7일까지)

- 슬롯은 영업시간·휴무일·간격 설정으로 만듭니다. 매일 00:05, 서버 시작, 설정 저장 때 실행합니다.
- 지난 시간은 빼고, 마감된 시간은 `available: false`로 내려줍니다.
- 예약은 `reserved_count`가 정원보다 작을 때만 늘리는 UPDATE 한 번으로 처리해 동시에 주문해도 정원을 넘지 않습니다.

## 주문 API (로그인 필요)

| 메서드 | 경로 | 설명 |
|---|---|---|
| POST | `/api/v1/orders` | 주문서 생성. `{"pickupSlotId": 1, "items": [{"optionId": 10, "quantity": 2}], "requestMemo": "..."}` |
| GET | `/api/v1/orders?page=&size=` | 내 주문 목록 (최신순) |
| GET | `/api/v1/orders/{orderNo}` | 내 주문 상세 |

- 생성한 주문은 결제 대기(`PENDING_PAYMENT`)다. 금액은 서버가 계산하고, 상품명·가격은 주문 당시 값을 저장한다.
- 주문번호는 `BP20261017-0001` 형식(날짜별 일련번호), 픽업 코드는 4자리 숫자다.
- 생성할 때 픽업 자리를 잡는다. 재고는 결제 승인 때 뺀다.
- 거절 코드: `ORDERING_PAUSED`, `OPTION_NOT_FOUND`, `OUT_OF_STOCK`, `PICKUP_SLOT_UNAVAILABLE`, `PICKUP_SLOT_FULL`
- 상태 전이 규칙은 `OrderStatus`에 있고, 바뀔 때마다 `order_status_history`에 남는다.

## 결제 API (로그인 필요)

| 메서드 | 경로 | 설명 |
|---|---|---|
| POST | `/api/v1/payments/confirm` | 결제 승인. `{"paymentKey": "...", "orderId": "BP20261017-0001", "amount": 3200}` |

- 토스페이먼츠 시크릿 키를 `TOSS_SECRET_KEY` 환경변수로 넣는다. 키가 없으면 승인은 `PAYMENT_FAILED`다.
- 금액, 주문 상태, 일시중지, 픽업 시간, 재고를 확인한 뒤 마지막에 토스에 승인을 요청한다. 승인에 실패하면 재고와 주문 상태가 그대로다.
- 승인되면 주문은 `PAID`가 되고, 재고를 빼고, 주문한 옵션을 장바구니에서 지운다.
- 같은 요청을 다시 보내면 한 번만 처리한다. 응답을 못 받았거나 이미 처리된 결제라고 하면 토스에 조회해 확인한다.
- 거절 코드: `ORDER_NOT_FOUND`, `INVALID_ORDER_STATUS`, `PAYMENT_AMOUNT_MISMATCH`, `ORDERING_PAUSED`, `PICKUP_SLOT_UNAVAILABLE`, `OUT_OF_STOCK`, `PAYMENT_REJECTED`(토스 거절 사유가 message), `PAYMENT_FAILED`

## 테스트

```bash
./gradlew test
```

통합 테스트는 Testcontainers로 MySQL을 띄우므로 **Docker가 켜져 있어야** 한다.

PR과 main push마다 GitHub Actions(`.github/workflows/ci.yml`)가 `./gradlew build`를 실행한다. 실패하면 Actions 실행 화면의 `test-report` 아티팩트에서 HTML 리포트를 받을 수 있다.

## 구조

```
src/main/java/com/bestpay
├── BestPayApplication.java
├── auth/                          # 카카오 로그인, 토큰 발급/재발급/로그아웃
│   ├── kakao/KakaoOAuthClient     # 카카오 API 호출
│   └── service/TokenService       # 리프레시 토큰 rotation
├── user/                          # 회원, GET /me
├── pickup/                        # 픽업 슬롯 생성·예약
├── product/                       # 카테고리·상품·옵션·재고 조회
│   └── repository/ProductSpecs    # 목록 조건·FULLTEXT 검색
├── cart/                          # 장바구니
├── order/                         # 주문 생성·조회, 상태 전이
├── payment/                       # 토스페이먼츠 결제 승인
├── store/                         # 매장 정보·운영 설정
└── global
    ├── common/BaseTimeEntity      # created_at, updated_at 자동 기록
    ├── config/                    # JPA Auditing, Clock, SecurityConfig
    ├── security/                  # JwtProvider, JwtAuthenticationFilter, AuthUser
    ├── response/ApiResponse       # { success, data, error }
    └── error/                     # ErrorCode, BusinessException, GlobalExceptionHandler
src/main/resources
├── application.yml / -local.yml / -prod.yml
└── db/migration/
    ├── V1__init.sql               # 초기 스키마 + 샘플 매장 데이터
    ├── V2__refresh_tokens.sql
    ├── V3__store_location.sql
    └── V4__order_sequences.sql    # 주문번호 일련번호
└── db/seed-local/                 # 로컬 전용 샘플 데이터
```

## 규칙

- 스키마 변경은 `V2__설명.sql` 처럼 **새 Flyway 파일**로만 (`ddl-auto: validate`). 이미 적용된 파일은 수정하지 않는다.
- 서비스에서 실패는 `throw new BusinessException(ErrorCode.XXX)`, 컨트롤러는 `ApiResponse.ok(data)` 반환.
- 상태값 컬럼은 VARCHAR + `@Enumerated(EnumType.STRING)`.
