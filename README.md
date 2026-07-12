# RECORD

## 개인 메모 · 진행상태 관리 서비스

메모를 등록하고 `할 일 / 진행 중 / 완료` 상태로 진행 상황을 관리하는 개인용 웹 애플리케이션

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
  - H2 DB (In-Memory)
  - Redis — 리프레시 토큰(RTR) 저장소

- 빌드
  - Backend : Gradle 9.5.1 (Wrapper)
  - Frontend : npm + Vite

- 테스트
  - JUnit 5, MockK, spring-security-test

---

### 빌드 및 실행

> 백엔드 빌드/실행에는 **JDK 21 이상**이 필요 (`JAVA_HOME`을 JDK 21로 지정)
> 리프레시 토큰을 Redis에 저장하므로 로컬에서 백엔드를 띄우려면 Redis가 먼저 떠 있어야 함(`localhost:6379`, 환경변수 `REDIS_HOST`/`REDIS_PORT`로 변경 가능)

- Redis (최초 1회, 이후 계속 떠 있으면 됨)
```
$ docker run -d --name record-redis -p 6379:6379 redis:7-alpine
```

- 백엔드
```
$ ./gradlew clean build
$ java -jar build/libs/record-0.0.1-SNAPSHOT.jar
```
  - `http://localhost:8080` 에서 실행

- 프론트엔드
```
$ cd frontend
$ npm install
$ npm run dev
```
  - `http://localhost:5173` 에서 실행 (`/api` 요청은 8080 백엔드로 프록시)

- 기본 계정 (앱 최초 기동 시 자동 생성)
  - `admin` / `admin123` (ADMIN)
  - `user` / `user123` (USER) — 샘플 메모 3건 포함

---

### 주요 기능

- 사용자 인증
  - 회원가입 / 로그인 (JWT 발급)
- 메모 관리
  - 메모 등록 · 조회 · 수정 · 삭제
  - 진행상태 변경 (할 일 / 진행 중 / 완료)
  - 상태 필터 및 제목·내용 키워드 검색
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
- `com.myrecord.domain` 하위를 **도메인 단위(`user`, `memo`)로 분리**하여 관리 용이성 확보
- 모든 엔티티는 공통 필드(생성일시·수정일시)를 정의한 `BaseEntity`를 상속

### 데이터 접근
- 단순 조회는 Spring Data JPA **파생 쿼리 메서드**로 처리
- 동적 조건(상태 필터 + 키워드 검색)은 **QueryDSL** 커스텀 리포지토리(`MemoRepositoryImpl.search`)로 구현
- 메모 조회·수정은 항상 `userId` 소유권 조건을 함께 걸어 **본인 데이터만 접근** 가능하도록 보장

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

---

### 프로젝트 구조 (간략)

```
RECORD
├─ src/main/kotlin/com/myrecord
│  ├─ common          # BaseEntity, 공통 응답, 예외 처리
│  ├─ config          # Security, Web(CORS), QueryDSL 설정
│  ├─ security        # JWT 토큰/필터, RefreshTokenService(Redis 기반 RTR)
│  └─ domain
│     ├─ user         # 회원가입 · 로그인
│     └─ memo         # 메모 · 진행상태 (controller / service / repository / dto / entity)
├─ src/test/kotlin    # 단위 테스트 (JUnit5 + MockK)
└─ frontend
   └─ src
      ├─ api          # axios 인스턴스 및 API 모듈
      ├─ stores       # Pinia (auth)
      ├─ router
      └─ views        # LoginView, HomeView
```

---