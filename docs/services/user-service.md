# user-service

Port **8081** · DB **user_db** · Produces **user.registered**, **user.password-reset-requested**

## Endpoints
| Method | Path | Auth | Request | Response | Errors |
|---|---|---|---|---|---|
| POST | `/api/v1/auth/register` | public | `{email, password, fullName}` | 201 `UserResponse` | 400 validation, 409 email exists |
| POST | `/api/v1/auth/login` | public | `{email, password}` | 200 `{accessToken, tokenType, expiresInSeconds}` | 400, 401 |
| GET | `/api/v1/users/me` | Bearer JWT | — | 200 `UserResponse` | 401, 404 |
| PUT | `/api/v1/users/me` | Bearer JWT | `{fullName, phone?}` | 200 `UserResponse` | 400, 401, 409 concurrent update |
| PUT | `/api/v1/users/me/password` | Bearer JWT | `{currentPassword, newPassword}` | 204 | 400 wrong current / weak new |
| GET | `/api/v1/users/me/addresses` | Bearer JWT | — | 200 `AddressResponse[]` | 401 |
| GET | `/api/v1/users/me/addresses/{id}` | Bearer JWT | — | 200 `AddressResponse` | 404 (also for other users' ids) |
| POST | `/api/v1/users/me/addresses` | Bearer JWT | `AddressRequest` (+`makeDefault`) | 201 | 400 |
| PUT | `/api/v1/users/me/addresses/{id}` | Bearer JWT | `AddressRequest` | 200 | 400, 404 |
| DELETE | `/api/v1/users/me/addresses/{id}` | Bearer JWT | — | 204 | 404 |
| POST | `/api/v1/auth/password-reset/request` | public | `{email}` | **always 202** | 400 |
| POST | `/api/v1/auth/password-reset/confirm` | public | `{token, newPassword}` | 204 | 400 invalid/expired/used |

Swagger UI: http://localhost:8081/swagger-ui.html · Errors use RFC 7807 `ProblemDetail`.

Password rules: 8–72 chars (72 = BCrypt input limit), at least one letter and one digit.

## Class diagram
```mermaid
classDiagram
    class User {
      Long id
      String email
      String passwordHash
      String fullName
      String phone
      Role role
      UserStatus status
      LocalDateTime createdAt
      LocalDateTime updatedAt
      long version
      +isActive() boolean
    }
    class Role { <<enum>> CUSTOMER ADMIN }
    class UserStatus { <<enum>> ACTIVE DISABLED }
    class UserRepository { <<interface>> +findByEmailIgnoreCase() +existsByEmailIgnoreCase() }
    class AuthService { +register(RegisterRequest) UserResponse +login(LoginRequest) AuthResponse }
    class UserService { +getById(Long) UserResponse }
    class JwtService { +issueAccessToken(User) String +parse(String) Optional~AuthenticatedUser~ }
    class JwtAuthenticationFilter
    class UserEventPublisher { +on(UserRegisteredEvent) }
    class AuthController
    class UserController
    User --> Role
    User --> UserStatus
    AuthController --> AuthService
    UserController --> UserService
    AuthService --> UserRepository
    AuthService --> JwtService
    AuthService ..> UserRegisteredEvent : publishes
    UserEventPublisher ..> UserRegisteredEvent : sends to Kafka after commit
    JwtAuthenticationFilter --> JwtService
    UserService --> UserRepository
```

## ER diagram
```mermaid
erDiagram
    USERS ||--o{ ADDRESSES : has
    USERS ||--o{ PASSWORD_RESET_TOKENS : requests
    ADDRESSES {
      BIGINT id PK
      BIGINT user_id FK
      VARCHAR label
      VARCHAR recipient_name
      VARCHAR phone
      VARCHAR line1
      VARCHAR line2
      VARCHAR city
      VARCHAR state
      VARCHAR postal_code
      VARCHAR country
      BIT is_default
      DATETIME created_at
      DATETIME updated_at
    }
    PASSWORD_RESET_TOKENS {
      BIGINT id PK
      BIGINT user_id FK
      CHAR token_hash UK "SHA-256 hex"
      DATETIME expires_at
      DATETIME used_at
      DATETIME created_at
    }
    USERS {
      BIGINT id PK
      VARCHAR email UK
      VARCHAR password_hash
      VARCHAR full_name
      VARCHAR phone
      VARCHAR role
      VARCHAR status
      DATETIME created_at
      DATETIME updated_at
      BIGINT version
    }
```

## Register flow
```mermaid
sequenceDiagram
    Client->>AuthController: POST /auth/register
    AuthController->>AuthService: register(req) [@Valid]
    AuthService->>UserRepository: existsByEmailIgnoreCase
    AuthService->>UserRepository: saveAndFlush(User with BCrypt hash)
    AuthService-->>UserEventPublisher: ApplicationEvent UserRegisteredEvent
    Note over UserEventPublisher: fires AFTER_COMMIT only
    UserEventPublisher->>Kafka: user.registered (key = userId)
    AuthController-->>Client: 201 UserResponse
```

## Password reset flow
```mermaid
sequenceDiagram
    Client->>AuthController: POST /auth/password-reset/request {email}
    AuthController->>PasswordResetService: request(email)
    alt active user exists
      PasswordResetService->>DB: mark older unused tokens used
      PasswordResetService->>DB: save SHA-256(token), expires = now + 15m
      PasswordResetService-->>Kafka: user.password-reset-requested (raw token), after commit
    end
    AuthController-->>Client: 202 (same response either way)
    Kafka-->>notification-service: email with reset link
    Client->>AuthController: POST /auth/password-reset/confirm {token, newPassword}
    PasswordResetService->>DB: find by SHA-256(token); unused & unexpired?
    PasswordResetService->>DB: update password hash, mark token used
    AuthController-->>Client: 204
```

## Key decisions
- **JWT (stateless) over server sessions** — any service/gateway can validate without calling user-service. Claims: `sub`=userId, `email`, `role`, `jti`, `iss`, `exp`. TTL 1h (`JWT_TTL`).
- **BCrypt (cost 10)** for password hashing.
- **Email normalized** (trim + lowercase) and protected by a **DB unique index**; a race between two registrations is translated to 409.
- **Login returns one generic 401** for unknown email / wrong password / disabled user — avoids user enumeration.
- **Event after commit** via `@TransactionalEventListener(AFTER_COMMIT)` so consumers never see rolled-back users.
  *Limitation:* if Kafka is down at that moment the event is lost (dual-write). Fix = **Transactional Outbox** (write event to an `outbox` table in the same transaction, relay to Kafka) — candidate for report "improvements".
- Enums stored as `VARCHAR` (`@JdbcTypeCode(SqlTypes.VARCHAR)`) — Hibernate 6 otherwise expects MySQL `ENUM`, which is painful to migrate.
- `@Version` column for optimistic locking on profile updates → 409 on concurrent edit.
- **Reset tokens:** 256-bit `SecureRandom`, URL-safe; only the **SHA-256 hash** is stored (a DB leak can't be replayed);
  15-min TTL; single-use; a new request invalidates older tokens; request endpoint always returns 202 (no account enumeration).
  SHA-256 (not BCrypt) is fine here because the token is high-entropy random, not a human password.
- **Addresses** reference `user_id` (no JPA association) — keeps the User aggregate small; FK + `ON DELETE CASCADE` in DB.
  First address is default automatically; exactly one default; deleting the default promotes the oldest remaining.
  Other users' address ids return **404, not 403**, to avoid leaking existence.
- **Shared password policy** via a composed `@StrongPassword` constraint (register, change, reset).
- **Logout** is client-side (discard token) with a 1h TTL. Server-side revocation (Redis `jti` denylist checked at the gateway) is a documented improvement.

## Tests
| Test | Type | Needs Docker |
|---|---|---|
| `JwtServiceTest` | unit: round trip, expiry, wrong key, wrong issuer, garbage | no |
| `AuthServiceTest` | unit (Mockito): register, duplicate, race, login ok/wrong/unknown/disabled | no |
| `UserServiceTest` | unit: profile update, change password ok / wrong current | no |
| `AddressServiceTest` | unit: first-is-default, default switching, delete promotes, cross-user 404 | no |
| `PasswordResetServiceTest` | unit: unknown email silent, hash-only storage, TTL, single use, expired/used/unknown | no |
| `AuthAndUserControllerTest` | `@WebMvcTest` + real security config: all endpoints' status codes, validation, auth | no |
| `UserRepositoryIT` | `@DataJpaTest` on MySQL Testcontainer: Flyway + schema validation, unique index | yes |
| `UserServiceApplicationIT` | full app on MySQL + Kafka: register → login → /me → event; address + reset token via Kafka → confirm → login with new password → token reuse rejected | yes |

`mvn -pl services/user-service test` → unit + slice tests. `mvn -pl services/user-service verify` → also ITs.

## Improvements (for report)
- Transactional Outbox for events; Redis `jti` denylist for logout; rate-limit reset requests per email/IP; email verification on register.
