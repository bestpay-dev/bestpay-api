# bestpay-api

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

## 테스트

```bash
./gradlew test
```

## 구조

```
src/main/java/com/bestpay
├── BestPayApplication.java
└── global
    ├── common/BaseTimeEntity      # created_at, updated_at 자동 기록
    ├── config/JpaConfig           # JPA Auditing
    ├── response/ApiResponse       # { success, data, error }
    └── error/                     # ErrorCode, BusinessException, GlobalExceptionHandler
src/main/resources
├── application.yml / -local.yml / -prod.yml
└── db/migration/V1__init.sql     # 초기 스키마 + 샘플 매장 데이터
```

## 규칙

- 스키마 변경은 `V2__설명.sql` 처럼 **새 Flyway 파일**로만 (`ddl-auto: validate`). 이미 적용된 파일은 수정하지 않는다.
- 서비스에서 실패는 `throw new BusinessException(ErrorCode.XXX)`, 컨트롤러는 `ApiResponse.ok(data)` 반환.
- 상태값 컬럼은 VARCHAR + `@Enumerated(EnumType.STRING)`.
