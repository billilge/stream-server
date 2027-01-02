# Config & Auth — 설정 바인딩 & 인증/권한 컨벤션 (Java 21)

> 이 문서는 모듈별 설정 관리, `@ConfigurationProperties` 바인딩, `PrincipalProvider` 인증 흐름, role/부서(Department) 권한 모델을 다룬다.
> 설정값 추가, 인증·인가가 필요한 API 작업 시 참조한다.
> 레거시 시스템(`USER/ADMIN/WORKER/GA`) 흡수 마이그레이션은 `role-migration-plan.md`(계획, 미구현) 참조.

---

## 1. 모듈별 yml 관리

각 모듈은 자신의 설정값을 `src/main/resources/application-{모듈명}.yml`에 정의하고, `bootstrap`의 `application.yml`에서 `spring.config.import`로 가져온다.

```yaml
# bootstrap/application.yml
spring:
  config:
    import:
      - classpath:application-gateway-auth.yml
      - classpath:application-common-api.yml
```

> `bootstrap`에 설정을 직접 작성하지 않는다. 설정 소유권은 해당 모듈에 있다.
> 각 모듈 yml이 classpath에 올라오려면 `bootstrap`이 그 모듈을 `implementation`으로 **직접** 의존해야 한다.

---

## 2. 환경변수 관리

yml에서 `${ENV_VAR}`로 참조할 때는 반드시 루트 `.env.example`에도 항목을 추가한다.

```yaml
# application-gateway-auth.yml
jwt:
  secret-key: ${JWT_SECRET_KEY}
  issuer: ${JWT_ISSUER}
  access-token-expiry: ${JWT_ACCESS_TOKEN_EXPIRY:3600000}
  refresh-token-expiry: ${JWT_REFRESH_TOKEN_EXPIRY:14d}
```

- 기본값(`${VAR:default}`)이 있으면 `.env.example`에도 동일 값을 예시로 기재한다.
- 필수값(`${VAR}`)은 의도를 나타내는 플레이스홀더를 쓴다.
- `.env.example`은 커밋하고, 실제 값이 담긴 `.env`는 커밋하지 않는다.

---

## 3. 설정 바인딩

- `@ConfigurationProperties`를 사용한다(`@Value` 금지). `record`로 선언하고 `bootstrap`에서 `@ConfigurationPropertiesScan`으로 활성화한다.

```java
// gateway:auth — JwtProperties.java
@ConfigurationProperties(prefix = "jwt")
public record JwtProperties(
    String secretKey,
    String issuer,
    long accessTokenExpiry
) {}
```

---

## 4. 권한 모델 (2계층)

이 플랫폼은 단일 학생회이므로 테넌트 식별자(매장/학생회 ID 등)가 없다. 권한은 두 계층으로 나눈다.

1. **기본 role — `STUDENT` / `ADMIN`**: URL 패턴 인가의 축. 학생 앱(`/v1/app/**`)은 `STUDENT`, 운영진 콘솔(`/v1/admin/**`)은 `ADMIN`으로 1차 인가한다.
2. **부서(Department)**: `ADMIN`에게만 추가로 부여되는 세밀 권한. 학생회 부서 단위 authority로, `DEPT_` 접두사를 붙여 role과 구분한다(예: `DEPT_GENERAL_AFFAIRS`). 사물함 승인은 복지부만, 회비는 총무부만 같은 부서 단위 인가에 쓴다.

```java
// core:common — Role.java
public enum Role { STUDENT, ADMIN }

// core:common — Department.java (예시 — 실제 부서 목록 확정 후 반영)
public enum Department {
    GENERAL_AFFAIRS,   // 총무부
    PLANNING,          // 기획부
    PR,                // 홍보부
    WELFARE            // 복지부
    // ...
}
```

> 한 관리자의 Spring Security 권한은 `ADMIN` + `DEPT_*`(소속 부서만큼) 형태로 조립된다. `STUDENT`에는 부서가 없다.

### 4-1. 토큰 claim

로그인하면 Access Token(HS256)과 Refresh Token을 함께 발급한다. 아래 claim은 Access Token의 것이며, 테넌트 claim은 없다.

| Claim | 타입 | 설명 |
| --- | --- | --- |
| `iss` | String | `jwt.issuer` |
| `sub` | String | userId (숫자 문자열) |
| `iat` / `exp` | Instant | 발급·만료 |
| `roles` | List\<String\> | `Role.name()` 목록 (`STUDENT` 또는 `ADMIN`) |
| `departments` | List\<String\> | `Department.name()` 목록. **`ADMIN`만 채워지며, `STUDENT`는 빈 배열** |

**Refresh Token**은 JWT가 아닌 불투명 랜덤 문자열이다. 원문은 클라이언트만 갖고, Valkey(`infrastructure:redis`)에는 SHA-256 해시만 저장한다.

- 토큰은 `refresh-token:{hash}`에 두고 만료 시각에 TTL로 지운다. 회원 단위로 지우려고 `refresh-token:member:{memberId}`, 공용 비밀번호 변경 때 지우려고 `refresh-token:client:ADMIN`에 해시 목록(ZSET, 점수는 만료 시각)을 둔다
- Valkey에 닿지 못하거나 응답이 늦으면 `SERVICE_UNAVAILABLE`(503)이다

- 만료는 `jwt.refresh-token-expiry`(기본 14일). 도메인 모듈은 설정을 바인딩할 수 없어 `AuthTokenIssuer.calculateRefreshTokenExpiresAt()`이 만료 시각을 계산해 넘긴다
- 로그인(기기)마다 따로 발급하고, 받은 로그인을 `client`(`APP`/`ADMIN`)로 남긴다. 학생 앱과 운영진 콘솔이 `POST /v1/auth/refresh` 하나로 재발급하며, 새 토큰은 쓴 토큰의 `client`를 이어받는다
- 재발급하면 쓴 토큰을 `GETDEL`로 꺼내며 지우고 새 토큰을 준다(회전). 같은 토큰으로 동시에 와도 하나만 값을 받는다. role·부서는 토큰이 아니라 회원에서 다시 읽으므로, 권한 변경은 다음 재발급(최대 Access Token 수명) 안에 반영된다
- 로그아웃(`POST /v1/auth/logout`)은 그 기기의 토큰만, 탈퇴는 회원의 토큰을 모두, 운영진 공용 비밀번호 변경은 `ADMIN` 토큰을 모두 지운다. 이미 발급된 Access Token은 만료까지 유효하다

**토큰 전달 방식**은 클라이언트마다 다르다. 액세스 토큰은 모두 응답 본문으로 받고 `Authorization: Bearer` 헤더로 보낸다.

| 클라이언트 | 리프레시 토큰 받기 | 리프레시 토큰 보내기 |
| --- | --- | --- |
| 학생 웹(브라우저) | HttpOnly 쿠키 `refresh_token`(`Path=/v1/auth`, Refresh Token 수명) | 쿠키 |
| 학생 앱(웹뷰) | 로그인은 웹뷰 쿠키로 받고 앱이 네이티브로 꺼내 보안 저장소에 옮긴다. 재발급은 응답 본문 | 본문 `refreshToken`(앱이 직접 호출) |
| 운영진 콘솔 | 응답 본문 | 본문 `refreshToken` |

- 쿠키는 `CookieWriter`(`common-api`)가 쓰고 지운다. 속성은 `auth.cookie.*`(`AUTH_COOKIE_SECURE`·`AUTH_COOKIE_SAME_SITE`·`AUTH_COOKIE_DOMAIN`, `AuthCookieProperties`)이고, 이름·경로·수명은 쿠키를 쓰는 컨트롤러가 정한다
- 재발급·로그아웃은 본문에 `refreshToken`이 있으면 본문을, 없으면 리프레시 쿠키를 쓴다. 학생 앱은 웹뷰 쿠키를 보안 저장소로 옮긴 뒤 본문으로 부르는데, Android는 앱 요청에도 웹뷰 쿠키가 실리기 때문이다. 재발급이 실패해도 쿠키를 지우지 않는다(동시 재발급에서 진 쪽이 이긴 쪽의 새 쿠키를 지우지 않게)
- 쿠키를 쓰므로 CORS는 `allowCredentials`를 켜고 허용 origin을 정확한 값으로 둔다. 쿠키는 `/v1/auth`에만 붙으므로 일반 API는 CSRF 대상이 아니다

### 4-2. PrincipalProvider

`core:common`에 인증 추상을 두고, `gateway:auth`가 `SecurityContextHolder` 기반으로 구현한다.

```java
// core:common — PrincipalProvider.java
public interface PrincipalProvider {
    Long userId();
    Set<Role> roles();
    Set<Department> departments();   // STUDENT면 빈 Set
    String accessToken();            // 요청의 JWT 원문. AI 서버 중계처럼 학생 권한으로 대신 부를 때만 쓴다
}
```

### 4-3. 인증/인가 흐름

```
HTTP Request (Authorization: Bearer <token>)
    ↓
JwtAuthFilter                   — 토큰 검증 → SecurityContextHolder에 UserAuthentication 저장
                                  (권한: ADMIN/STUDENT + DEPT_*)
    ↓
SecurityConfig                  — URL 패턴별 hasAuthority(Role)로 1차 인가
                                  (/v1/admin/** → ADMIN, /v1/app/** → STUDENT)
    ↓
{Role}ApiUserArgumentResolver   — 해당 role 없으면 BusinessException(FORBIDDEN),
                                  있으면 {Role}ApiUser 스냅샷 생성 후 주입
    ↓
Controller / UseCase            — 부서 단위 인가는 DepartmentAccessChecker로 별도 검증 (4-4절)
```

> `authorizeHttpRequests` 규칙은 선언 순서대로 매칭되므로 role별 패턴을 `anyRequest`보다 먼저 선언한다.
> 권한 문자열은 `Role.X.name()`(예: `"ADMIN"`)을 그대로 쓴다. `"ROLE_"` 접두사가 없으므로 `hasRole()`이 아니라 `hasAuthority()`를 쓴다.

### 4-4. 부서(Department) 인가 — 별도 검증 클래스

부서 단위 인가는 인증 컨텍스트(누가 어떤 부서 권한을 갖는가)에 의존하므로 **`gateway:auth`의 별도 클래스 `DepartmentAccessChecker`**로 검증한다. `core:domain`에 두지 않는다(도메인이 인증 개념을 알면 안 됨). api의 UseCase/Controller가 주입받아 호출한다.

```java
// gateway:auth — DepartmentAccessChecker.java
@Component
@RequiredArgsConstructor
public class DepartmentAccessChecker {

    private final PrincipalProvider principalProvider;

    // 요구 부서 권한이 없으면 403
    public void requireDepartment(Department required) {
        if (!principalProvider.departments().contains(required)) {
            throw new BusinessException(CommonErrorCode.FORBIDDEN);
        }
    }
}
```

```java
// api:admin-api — 사물함 승인은 복지부만
@Component
@RequiredArgsConstructor
public class LockerApprovalUseCase {

    private final DepartmentAccessChecker departmentAccessChecker;
    private final LockerService lockerService;

    public void approve(Long userId, Long applicationId) {
        departmentAccessChecker.requireDepartment(Department.WELFARE);
        lockerService.approve(applicationId);
    }
}
```

> 정적 부서 권한만 필요한 단순 엔드포인트는 `@PreAuthorize("hasAuthority('DEPT_WELFARE')")`로 선언적으로 걸어도 된다. 그러나 데이터에 따라 달라지는 인가나 여러 부서 조합 검증은 `DepartmentAccessChecker`를 사용한다 — 이 프로젝트의 기본은 `DepartmentAccessChecker`다.

### 4-5. 모듈별 역할

| 모듈 | 파일 | 역할 |
| --- | --- | --- |
| `core:common` | `auth/PrincipalProvider.java` | 인터페이스 (`userId()`, `roles()`, `departments()`) |
| `core:common` | `auth/Role.java` | `STUDENT`, `ADMIN` |
| `core:common` | `auth/Department.java` | 부서 enum (`DEPT_*` authority의 원천) |
| `gateway:auth` | `security/SecurityPrincipalProvider.java` | `SecurityContextHolder` 기반 구현 |
| `gateway:auth` | `security/DepartmentAccessChecker.java` | 부서 인가 검증 (별도 클래스) |
| `gateway:auth` | `jwt/JwtProvider.java` / `jwt/JwtAuthFilter.java` | JWT 생성·파싱 / 토큰 검증 |
| `gateway:auth` | `config/SecurityConfig.java` | FilterChain, URL 패턴별 role 인가 |
| `api:common-api` | `common/ApiUser.java` | 인증 사용자 스냅샷 인터페이스 |
| `api:{client}-api` | `api/{client}/{Client}ApiUser.java`, `api/{client}/resolver/{Client}ApiUserArgumentResolver.java` | 클라이언트 전용 `ApiUser` + 주입 (`architecture.md` 2-2절) |

---

## 5. 사용 규칙

### Controller

어노테이션 없이 자신이 속한 role 모듈의 `ApiUser` 구현체로 선언하면 자동 주입된다.

```java
// api:app-api
@PostMapping
public ApiResponse<Void> apply(
    StudentApiUser apiUser,
    @Valid @RequestBody RentalApplyRequest request
) {
    rentalService.apply(apiUser.userId(), request.toCommand());
    return ApiResponse.success();
}
```

### Swagger 인터페이스(`*Api`)

`@Parameter(hidden = true)`를 붙인다.

```java
ApiResponse<Void> apply(
    @Parameter(hidden = true) StudentApiUser apiUser,
    @Valid @RequestBody RentalApplyRequest request
);
```

### Service

`apiUser.userId()`를 꺼내 `Long`으로 전달한다. Service는 `ApiUser`에 의존하지 않는다.

### 인증 불필요 API

공개 엔드포인트는 **`gateway:auth`의 `PublicEndpoints` enum을 단일 진실 원천으로** 관리한다. 여기에 URL 패턴만 추가하면 Security permitAll과 Swagger 문서 표기(아래 "Swagger 보안 요구사항 표기")가 함께 맞춰진다. Controller에서는 `ApiUser` 파라미터를 선언하지 않는다.

1. `PublicEndpoints`에 용도별로 패턴을 추가한다.

```java
// gateway:auth — PublicEndpoints.java
public enum PublicEndpoints {
    HEALTH_CHECK(List.of("/actuator/health")),
    SWAGGER(List.of("/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**")),
    AUTH(List.of("/v1/auth/login/*")),   // OAuth 로그인 (/v1/auth/login/{provider})
    TOKEN(List.of("/v1/auth/refresh", "/v1/auth/logout"));
    // ...
}
```

> `TOKEN`은 Access Token이 만료됐을 때도 부르는 경로라 `JwtAuthFilter`가 `Authorization` 헤더를 보지 않는다(`shouldNotFilter`). 다른 공개 경로는 헤더가 있으면 검사하므로, 만료된 토큰을 붙이면 401이다.

2. `SecurityConfig`는 `PublicEndpoints.allPatterns()`를 permitAll 대상으로 쓴다(이미 배선되어 있다). role별 패턴은 `anyRequest`보다 먼저 선언한다.

```java
http.authorizeHttpRequests(request -> request
    .requestMatchers(PublicEndpoints.allPatterns()).permitAll()
    .requestMatchers("/v1/admin/**").hasAuthority(Role.ADMIN.name())
    .requestMatchers("/v1/app/**").hasAuthority(Role.STUDENT.name())
    .anyRequest().authenticated()
);
```

### Swagger 보안 요구사항 표기

`OpenApiConfig`는 전역으로 JWT 보안 요구사항(`addSecurityItem`)을 걸어 **기본값을 "인증 필요"**로 둔다. 공개 API가 "인증 필요"로 잘못 표시되지 않도록, `PublicEndpoints`를 재사용하는 `OpenApiCustomizer`가 공개 경로의 보안 요구사항을 비운다.

```java
// api:common-api — PublicPathSecurityCustomizer.java
@Component
public class PublicPathSecurityCustomizer implements OpenApiCustomizer {

    @Override
    public void customise(OpenAPI openApi) {
        openApi.getPaths().forEach((path, item) -> {
            if (PublicEndpoints.isPublic(path)) {
                item.readOperations().forEach(operation -> operation.setSecurity(List.of()));
            }
        });
    }
}
```

> 공개 여부의 진실 원천은 `PublicEndpoints` 하나다. 여기만 갱신하면 permitAll과 Swagger 표기가 함께 맞춰지므로 둘이 어긋날 일이 없다.
> 핸들러 메서드만 알고 경로는 모르는 `OperationCustomizer`(→ `ApiErrorCodeCustomizer`) 대신, 경로를 아는 `OpenApiCustomizer`를 쓰는 이유가 이것이다. `isPublic`은 `PathPattern` 기반이라 `/v1/app/rentals/{id}` 같은 템플릿 경로도 매칭된다.

### 테스트 환경

`test` 프로파일에서 `PrincipalProvider` 스텁을 `@Primary`로 등록한다.

```java
@Profile("test")
@Primary
@Component
public class StubPrincipalProvider implements PrincipalProvider {
    @Override public Long userId() { return 1L; }
    @Override public Set<Role> roles() { return Set.of(Role.ADMIN); }
    @Override public Set<Department> departments() { return Set.of(Department.WELFARE); }
}
```
