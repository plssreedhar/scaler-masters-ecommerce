# user-service

Port **8081** · DB **user_db** · Produces **user.registered**

## Endpoints (Day 2)
| Method | Path | Auth | Request | Response | Errors |
|---|---|---|---|---|---|
| POST | `/api/v1/auth/register` | public | `{email, password, fullName}` | 201 `UserResponse` | 400 validation, 409 email exists |
| POST | `/api/v1/auth/login` | public | `{email, password}` | 200 `{accessToken, tokenType, expiresInSeconds}` | 400, 401 |
| GET | `/api/v1/users/me` | Bearer JWT | — | 200 `UserResponse` | 401, 404 |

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

## Key decisions
- **JWT (stateless) over server sessions** — any service/gateway can validate without calling user-service. Claims: `sub`=userId, `email`, `role`, `jti`, `iss`, `exp`. TTL 1h (`JWT_TTL`).
- **BCrypt (cost 10)** for password hashing.
- **Email normalized** (trim + lowercase) and protected by a **DB unique index**; a race between two registrations is translated to 409.
- **Login returns one generic 401** for unknown email / wrong password / disabled user — avoids user enumeration.
- **Event after commit** via `@TransactionalEventListener(AFTER_COMMIT)` so consumers never see rolled-back users.
  *Limitation:* if Kafka is down at that moment the event is lost (dual-write). Fix = **Transactional Outbox** (write event to an `outbox` table in the same transaction, relay to Kafka) — candidate for report "improvements".
- Enums stored as `VARCHAR` (`@JdbcTypeCode(SqlTypes.VARCHAR)`) — Hibernate 6 otherwise expects MySQL `ENUM`, which is painful to migrate.
- `@Version` column for optimistic locking on profile updates (Day 3).

## Tests
| Test | Type | Needs Docker |
|---|---|---|
| `JwtServiceTest` | unit: round trip, expiry, wrong key, wrong issuer, garbage | no |
| `AuthServiceTest` | unit (Mockito): register, duplicate, race, login ok/wrong/unknown/disabled | no |
| `AuthAndUserControllerTest` | `@WebMvcTest` + real security config: 201/400/409/200/401 | no |
| `UserRepositoryIT` | `@DataJpaTest` on MySQL Testcontainer: Flyway + schema validation, unique index | yes |
| `UserServiceApplicationIT` | full app on MySQL + Kafka Testcontainers: register → login → /me → event on Kafka | yes |

`mvn -pl services/user-service test` → unit + slice tests. `mvn -pl services/user-service verify` → also ITs.

## Day 3 backlog
- PUT `/users/me` (name, phone), addresses CRUD (`addresses` table, V2 migration)
- Password reset: request token (hashed, 15-min expiry) → `user.password-reset-requested` event → confirm endpoint
- Logout: JWT `jti` denylist in Redis until `exp`
