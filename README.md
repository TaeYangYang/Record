# WE NOTES

## 개인 메모 · 진행상태 관리 서비스

메모를 프로젝트(카테고리)별로 등록하고 `할 일 / 진행 중 / 완료` 상태로 진행 상황을 관리하는 개인용 웹 애플리케이션

---

### 개발환경

- 기본 환경
  - IDE : IntelliJ IDEA Ultimate
  - OS : Windows 11

- 백엔드
  - Kotlin 2.3.21
  - Spring Boot 4.1.0 (Java 21)
  - Spring Data JPA, Hibernate
  - QueryDSL 5.1.0
  - Spring Security + JWT (jjwt 0.12.6)

- 프론트엔드
  - Vue 3.5 + TypeScript
  - Vite 5
  - Pinia (상태관리), Vue Router, Axios
  - Tailwind CSS 3.4

- DB
  - 로컬(기본 프로필) : H2 DB (In-Memory, `ddl-auto: create-drop`)
  - 운영(`prod` 프로필) : MariaDB 11 (`ddl-auto: update`)
  - Redis 7 — 리프레시 토큰(RTR) 저장소

- 배포
  - Docker Compose (backend · frontend(nginx) · mariadb · redis)
  - GitHub Actions — `master` 푸시 시 오라클 서버에 SSH로 자동 배포

- 빌드
  - Backend : Gradle 9.5.1 (Wrapper)
  - Frontend : npm + Vite

- 테스트
  - JUnit 5, MockK, spring-security-test
  - embedded-redis — 실제 Redis 없이 `gradlew test` 실행 가능

---

### 빌드 및 실행

> 백엔드 빌드/실행에는 **JDK 21 이상**이 필요 (`JAVA_HOME`을 JDK 21로 지정)
> 리프레시 토큰을 Redis에 저장하므로 로컬에서 백엔드를 띄우려면 Redis가 먼저 떠 있어야 함(`localhost:6379`, 환경변수 `REDIS_HOST`/`REDIS_PORT`로 변경 가능)

- Redis (최초 1회, 이후 계속 떠 있으면 됨)
```
$ docker run -d --name we-notes-redis -p 6379:6379 redis:7-alpine
```

- 백엔드
```
$ ./gradlew clean build
$ java -jar build/libs/we-notes-0.0.1-SNAPSHOT.jar
```
  - `http://localhost:8080` 에서 실행

- 프론트엔드
```
$ cd frontend
$ npm install
$ npm run dev
```
  - `http://localhost:5173` 에서 실행 (`/api` 요청은 8080 백엔드로 프록시)

- 기본 계정 (로컬 기본 프로필에서 앱 기동 시 자동 생성, `prod` 프로필에서는 생성되지 않음)
  - `admin` / `admin123` (ADMIN)
  - `user` / `user123` (USER) — 샘플 메모 3건 포함

- Docker Compose (운영 구성)
```
$ cp .env.example .env    # JWT_SECRET, DB_PASSWORD, DB_ROOT_PASSWORD 값 입력
$ docker compose up -d --build
```
  - `http://localhost` (80) 에서 실행. backend(8080)는 호스트에 노출하지 않고 frontend nginx가 `/api`를 내부 프록시
  - backend는 `SPRING_PROFILES_ACTIVE=prod`로 기동되어 MariaDB를 사용

- 환경변수

| 이름 | 용도 | 비고 |
|---|---|---|
| `JWT_SECRET` | JWT 서명 키 (HS256, 32바이트 이상) | 미설정 시 로컬은 기본값 사용, 운영은 반드시 설정 |
| `DB_PASSWORD` | MariaDB 애플리케이션 계정 비밀번호 | Compose 필수 |
| `DB_ROOT_PASSWORD` | MariaDB root 비밀번호 | Compose 필수 |
| `REDIS_HOST` / `REDIS_PORT` | Redis 접속 정보 | 기본값 `localhost` / `6379` |
| `DB_HOST` / `DB_PORT` / `DB_NAME` / `DB_USER` | MariaDB 접속 정보 (`prod`) | Compose에서 지정 |

---

### 주요 기능

- 사용자 인증
  - 회원가입 / 로그인 / 로그아웃 (JWT 발급)
  - Access Token 만료 시 Refresh Token으로 자동 재발급
- 프로젝트(카테고리) 관리
  - 프로젝트 등록 · 조회 · 수정(이름 · 색상) · 삭제
  - 프로젝트 삭제 시 소속 메모는 삭제하지 않고 미분류로 전환
- 메모 관리
  - 메모 등록 · 조회 · 수정 · 삭제
  - 진행상태 변경 (할 일 / 진행 중 / 완료)
  - 상태 · 프로젝트 · 미분류 필터 및 제목·내용 키워드 검색
  - 상태별 개수 요약(대시보드 타일)
- 진행 기록
  - 메모별 진행 상황을 시간순 타임라인으로 기록·조회
  - 메모 삭제 시 진행 기록도 함께 정리

---

## 핵심 설계 및 해결 전략

### 인증 / 보안
- **JWT 기반 Stateless 인증** — Access Token(15분)은 서버가 세션 상태를 갖지 않아 다중 인스턴스 환경에 유리
- **Refresh Token Rotation(RTR)** — Refresh Token(14일)은 Redis에 저장, 매 refresh마다 회전(재발급)하고 기존 토큰은 즉시 폐기. 이미 폐기된 토큰이 재사용되면 탈취로 간주해 해당 사용자의 나머지 활성 토큰도 모두 폐기(`RefreshTokenService`)
- Refresh Token은 `HttpOnly`+`SameSite=Lax` 쿠키로만 전달(JS에서 접근 불가), Access Token은 응답 바디로 전달해 프론트 메모리에만 보관
- `JwtAuthenticationFilter`에서 Access Token을 검증하고 `SecurityContext`에 인증 정보를 주입
- 비밀번호는 `BCryptPasswordEncoder`로 단방향 암호화

### 도메인 구조
- `com.wenotes.domain` 하위를 **도메인 단위(`user`, `project`, `memo`)로 분리**하여 관리 용이성 확보
- 모든 엔티티는 공통 필드(생성일시·수정일시)를 정의한 `BaseEntity`를 상속

### 데이터 접근
- 단순 조회는 Spring Data JPA **파생 쿼리 메서드**로 처리
- 동적 조건(상태 · 프로젝트 · 미분류 필터 + 키워드 검색)은 **QueryDSL** 커스텀 리포지토리(`MemoRepositoryImpl.search`)로 구현
- 메모 · 프로젝트 조회·수정은 항상 사용자 소유권 조건을 함께 걸어 **본인 데이터만 접근** 가능하도록 보장
- 프로젝트명은 사용자별로 유일(`uk_projects_user_name`)

### 진행상태 관리
- 상태는 `MemoStatus` **enum(TODO / IN_PROGRESS / DONE)** 으로 관리 → 상태 추가 시 enum과 프론트 옵션만 확장
- 상태만 변경하는 별도 엔드포인트(`PATCH .../status`)를 두어 목록에서 즉시 상태 전환 가능
- 진행 과정은 별도 엔티티 `MemoProgress`로 분리해 메모별로 **여러 건을 시간순 타임라인**으로 누적 기록. 메모 삭제 시 진행 기록도 함께 삭제

### 응답 / 예외 처리
- 공통 응답 포맷 `ApiResponse<T>`(success · message · data)로 통일
- `GlobalExceptionHandler`(`@RestControllerAdvice`)에서 예외 유형별로 HTTP 상태와 메시지를 일관되게 매핑

### 프론트엔드
- **Pinia**로 인증 상태 관리, **Axios 인터셉터**로 JWT 자동 첨부 및 401 처리
- 스타일링은 **Tailwind CSS 유틸리티 클래스**로 구성

### 인프라 / 배포
- frontend 컨테이너의 **nginx가 정적 파일 서빙 + `/api` 리버스 프록시** 담당, backend 8080은 Docker 내부 네트워크에만 노출
- nginx **요청 제한** — API는 IP당 초당 10회(버스트 20), 정적/SPA는 초당 20회(버스트 40), IP당 동시 연결 30개, 초과 시 429
- GitHub Actions(`.github/workflows/deploy.yml`) — `master` 푸시 또는 수동 실행 시 서버에 SSH 접속 → `git reset --hard origin/master` → `docker compose up -d --build`
  - 접속 정보는 저장소 시크릿(`DEPLOY_HOST` / `DEPLOY_USER` / `DEPLOY_SSH_KEY`)으로 관리
  - 서버에는 추적되지 않는 `.env`, `compose.override.yaml`이 있어야 함

---

### 프로젝트 구조 (간략)

```
WE-NOTES
├─ src/main/kotlin/com/wenotes
│  ├─ common          # BaseEntity, 공통 응답, 예외 처리
│  ├─ config          # Security, Web(CORS), QueryDSL 설정
│  ├─ security        # JWT 토큰/필터, RefreshTokenService(Redis 기반 RTR)
│  └─ domain
│     ├─ user         # 회원가입 · 로그인
│     ├─ project      # 프로젝트(카테고리)
│     └─ memo         # 메모 · 진행상태 (controller / service / repository / dto / entity)
├─ src/main/resources # application.yaml(로컬), application-prod.yaml(운영)
├─ src/test/kotlin    # 단위 · 통합 테스트 (JUnit5 + MockK)
├─ frontend
│  ├─ nginx.conf      # 정적 서빙 · /api 프록시 · 요청 제한
│  └─ src
│     ├─ api          # axios 인스턴스 및 API 모듈 (auth, memo, project)
│     ├─ stores       # Pinia (auth)
│     ├─ router
│     └─ views        # LoginView, SignupView, HomeView
├─ compose.yaml       # backend · frontend · mariadb · redis
└─ .github/workflows  # 자동 배포
```

---