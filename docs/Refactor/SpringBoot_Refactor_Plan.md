# SmartParking Backend Refactoring Plan — Java EE Servlets to Spring Boot

> [!NOTE]
> **Document Scope & Purpose**
> This plan defines the end-to-end architecture, technical design, API compatibility contract, database migration strategy, and phased execution roadmap for refactoring the legacy SmartParking Java EE Servlet 4.0 / Ant / Tomcat backend ([src/java/](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/src/java/) and [web/](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/web/)) into the Spring Boot application scaffolded at [backend/](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/backend/).

---

## 1. Executive Summary & Confirmed Architecture Decisions

The legacy backend runs on Java EE Servlet 4.0 (`javax.servlet.*`), EclipseLink 2.7.7 JPA (`javax.persistence.*`), Gson, and manual in-memory concurrency stores (`TokenSessionStore`, `OtpStore`, `RateLimiter`), built via Ant (`build.xml`) and deployed on Tomcat under the `/Parking_Slot` context path.

The target platform at [backend/](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/backend/) initializes **Spring Boot 4.2.0** on **Java 25** (`com.parking_service.parking_service`). The refactor modernizes the runtime, persistence, security, email, and background execution layers while maintaining **strict drop-in API compatibility** for the React + Vite frontend ([frontend/](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/frontend/)).

### Confirmed Decision Register

| Architecture Area | Confirmed Decision | Rationale & Impact |
| --- | --- | --- |
| **Runtime & Framework** | **Spring Boot 4.2.0 + Java 25** (`spring.threads.virtual.enabled=true`) | Matches [backend/pom.xml](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/backend/pom.xml); adopts Jakarta EE 11, Spring Security 7, Hibernate 7, Jackson 3, and Java 25 Virtual Threads for I/O-bound DB/Redis/SMTP calls. |
| **Security & Session State** | **Spring Security + Redis** with **opaque 256-bit tokens** | Dual isolated realms (`SP_AUTH` for staff, `SP_CUST_AUTH` for customers), 8-hour sliding TTL in Redis, instant logout/token rotation, online staff presence tracking (`ZSET`), OTPs, OAuth nonces, and sliding-window rate limiting. |
| **Password Hashing** | **Custom `DelegatingPasswordEncoder`** (BCrypt default + legacy fallback) | Encodes all new/updated passwords with **BCrypt** while verifying legacy `PBKDF2$120000$...` (HMAC-SHA256), legacy 64-char SHA-256 hex, and legacy plaintext seed values (e.g. customer seed `'987654'`), upgrading hashes transparently to BCrypt on login. |
| **Google Sign-In** | **Spring Security OAuth2 JOSE (`NimbusJwtDecoder`)** | Replaces the custom RS256 JWK parser in [GoogleIdTokenVerifier.java](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/src/java/utils/GoogleIdTokenVerifier.java) with standard JWKS caching (`https://www.googleapis.com/oauth2/v3/certs`), `iss`/`aud`/`email_verified` validation, and single-use Redis OAuth `nonce` validation. |
| **API & Frontend Compatibility** | **Strict drop-in `/api/v1/*` compatibility**; drop `/Parking_Slot` | Preserves all `/api/v1/*` routes, HTTP verbs, status codes, JSON envelopes, dual `SP_AUTH`/`SP_CUST_AUTH` cookies + Bearer + `?token=`, and dual JSON + `application/x-www-form-urlencoded` inputs. Updates [vite.config.ts](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/frontend/vite.config.ts) proxy to `http://127.0.0.1:8080`. |
| **Persistence & Mapping** | **Spring Data JPA (Hibernate) + Flyway + `JpaSpecificationExecutor` + Lombok + Java Records / MapStruct** | Replaces `BaseJpaDao`, Criteria boilerplate, and `persistence.xml`. Lombok eliminates boilerplate on JPA entities (`@Getter`, `@Setter`, `@NoArgsConstructor`, `@Builder`) and services/controllers (`@RequiredArgsConstructor`, `@Slf4j`), while immutable request/response DTOs use Java `record`s mapped via MapStruct. Uses PostgreSQL native queries only where PostgreSQL-specific features are needed (`Analytics`, `Blacklist` normalization/`FOR UPDATE`). |
| **Validation & Errors** | **Jakarta Bean Validation + `@RestControllerAdvice`** | Declarative `@Valid` constraints on Java Record request DTOs paired with a global exception handler emitting exact legacy error JSON payloads. |
| **Email, Async & Storage** | **`spring-boot-starter-mail` + Thymeleaf + `@Async` (Virtual Threads) + local filesystem** | Migrates [storage/smtp/](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/storage/smtp/) templates into classpath Thymeleaf templates, preserves SMTP mock fallback when credentials are absent, and serves `/uploads/**` from configurable local disk storage. |
| **Package Organization** | **Package-by-feature** | Organizes `com.parking_service.parking_service` into `auth`, `staff`, `customer`, `blacklist`, `feedback`, `operationalexception`, `notification`, `audit`, `analytics`, `systemconfig`, and `common`. |
| **Domain & Schema Scope** | **Current 9-table PostgreSQL schema + all 22 controllers** | Targets [MainParkingDB.sql](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/database/db/MainParkingDB.sql), migrates every servlet (including `/api/v1/refund-exceptions` and `/api/v1/reports`), and fixes legacy schema/logic bugs. |

---

## 2. Legacy Backend Audit & Inventory

### Legacy Component Summary (`src/java/`)

| Layer | Legacy Artifacts | Count | Key Characteristics |
| --- | --- | --- | --- |
| **Controllers** | `controller.*`, `controller.feedback.FeedbackAPIController` | 23 classes (22 `@WebServlet` + `BaseHttpServlet`) | Manual `doGet`/`doPost`/`doPut`/`doDelete` routing via `pathSegments()`, manual CORS headers, mixed `HttpServletRequest.getParameter()` and `BaseHttpServlet` JSON/form parsing. |
| **Security Filter** | [ApiAuthFilter.java](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/src/java/filter/ApiAuthFilter.java) | 1 `@WebFilter` | Guards `/api/v1/*` across 3 zones (`auth`/`public`, `customer`, staff fail-closed) and extends sliding TTL via `touchToken()`. Controllers also re-check roles via `AuthUtils.requireRole(...)`. |
| **DAOs** | `dao.*`, `dao.exceptions.*` | 12 DAOs + 3 exceptions | EclipseLink `EntityManagerFactory` singleton (`JpaFactory`), manual `inTx`/`withEm` lambdas, Criteria API pagination, and PostgreSQL native SQL (`RETURNING`, `FOR UPDATE OF b`, `TO_CHAR`). |
| **Entities** | `dto.*` | 9 `@Entity` classes | `javax.persistence.*` + Lombok + `java.util.Date`; `OperationalException` includes `@Transient` regex parsers for `customerName`, `customerEmail`, `licensePlate`. |
| **Utilities & Constants** | `utils.*`, `constants.*` | 16 utils + 2 constants | `TokenSessionStore` (`ConcurrentHashMap`), `OtpStore`, `RateLimiter`, `PasswordUtils`, `GoogleIdTokenVerifier`, `EmailService`, `GmailNotifier`, `InputValidator`, `JsonResponse`, `SmartParkingConfig`. |
| **Templates & Assets** | `storage/smtp/*`, `web/uploads/feedback/*` | 4 template files + uploads | External `otp.html`, `notice.html`, `plain_text.txt`, `messages.properties`, and feedback upload attachments under `web/uploads/feedback/{id}/`. |
| **Tests** | `src/java/test/*` | 5 test classes | `AnalyticsFilterTest`, `AnalyticsReadModelIntegrationTest`, `AuditLogDaoTest`, `BlacklistAccountGateIntegrationTest`, `SystemConfigDaoTest`. |

### Legacy Quirks & Defects to Resolve During Refactor

| # | Legacy Defect / Quirk | Where Observed | Resolution in Spring Boot |
| --- | --- | --- | --- |
| 1 | **Staff soft-delete violates DB `CHECK` constraint**: `StaffManagementController.handleRemove` sets status to `"deleted"`, but `MainParkingDB.sql` defines `CK_staff_status CHECK (status IN ('ACTIVE', 'INACTIVE', 'LOCKED'))`. | [StaffManagementController.java](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/src/java/controller/StaffManagementController.java#L635), [MainParkingDB.sql](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/database/db/MainParkingDB.sql#L72) | Add Flyway migration `V2__allow_deleted_staff_status.sql` updating `CK_staff_status` to `IN ('ACTIVE', 'INACTIVE', 'LOCKED', 'DELETED')`. |
| 2 | **Inconsistent OTP & Reset Token TTLs**: `ForgotPasswordController` sets `OTP_EXPIRY_SECONDS = 10` (while email says 5 minutes); `CustomerAuthAPIController` calls `OtpStore.storeResetToken(..., 600)` where parameter is `expiryMinutes` (10 hours instead of 10 minutes). | [ForgotPasswordController.java](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/src/java/controller/ForgotPasswordController.java#L35), [CustomerAuthAPIController.java](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/src/java/controller/CustomerAuthAPIController.java#L442) | Standardize durations in `application.yaml` (`app.auth.otp-ttl: 5m`, `app.auth.reset-token-ttl: 10m`, `app.auth.nonce-ttl: 10m`, `app.auth.session-ttl: 8h`). |
| 3 | **Hardcoded super-admin emails** in `StaffJpaController.isProtectedSuperAdmin(...)`. | [StaffJpaController.java](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/src/java/dao/StaffJpaController.java#L263-L266) | Externalize to `app.security.protected-super-admins` list in `application.yaml`. |
| 4 | **Hardcoded support phone** (`"0813583888"`) in `BlacklistCheckController`. | [BlacklistCheckController.java](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/src/java/controller/BlacklistCheckController.java#L20) | Externalize to `app.support.phone` (with optional `system_config` override). |
| 5 | **Raw `new Thread(...)` email dispatch** in `FeedbackAPIController` without lifecycle management or shutdown hooks. | [FeedbackAPIController.java](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/src/java/controller/feedback/FeedbackAPIController.java#L216-L227) | Replace with Spring `@Async` using the Spring-managed Virtual Thread `AsyncTaskExecutor` and structured error logging. |
| 6 | **Raw exception leaks & `printStackTrace()`** in `StaffManagementController` / `AuditLogController` / `CustomerManagementController` (returning `e.getMessage()` in HTTP 500 responses). | [StaffManagementController.java](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/src/java/controller/StaffManagementController.java#L289-L290) | Handle unexpected exceptions in `@RestControllerAdvice`, log server-side with SLF4J, and return sanitized error JSON. |
| 7 | **Empty analytics stubs** in `AnalyticsJpaController` (`loadTimeBreakdown`, `loadNamedBreakdowns`, `totalSessions = 0`) left behind after booking removal. | [AnalyticsJpaController.java](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/src/java/dao/AnalyticsJpaController.java#L87-L92) | Preserve exact response shape in `AnalyticsService` so `/api/v1/reports` and `/api/v1/dashboard/staff` remain backward compatible without dead query clutter. |
| 8 | **Plaintext seed customer passwords & PBKDF2 staff hashes** in `MainParkingDB_SeedData.sql`. | [MainParkingDB_SeedData.sql](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/database/db/MainParkingDB_SeedData.sql#L25-L60) | Support multi-format verification in `LegacyCompatiblePasswordEncoder` and transparently re-hash to BCrypt upon successful login. |

---

## 3. Target Architecture & Package Layout

### System Architecture Diagram

```mermaid
flowchart LR
    UI["React + Vite Frontend (localhost:5173)"] -->|"Vite /api & /uploads proxy"| MVC["Spring MVC + @FlexiblePayload + Validation"]
    MVC --> SEC["Dual-Realm Spring Security Filter Chains"]
    SEC -->|"@Order(1) Public: /api/v1/auth/**, /api/v1/public/**, /uploads/**"| FEAT["Feature Services (Package-by-Feature)"]
    SEC -->|"@Order(2) Customer: /api/v1/customer/** (SP_CUST_AUTH)"| FEAT
    SEC -->|"@Order(3) Staff: /api/v1/** (SP_AUTH + RBAC)"| FEAT

    FEAT -->|"Spring Data JPA + Specifications + Native SQL"| PG[("PostgreSQL (mainparkingdb + Flyway)")]
    FEAT -->|"Sessions, Online ZSET, OTP, Nonce, Rate Limit"| REDIS[("Redis")]
    FEAT -->|"OAuth2 JOSE (JWKS)"| GOOGLE["Google Identity Services"]
    FEAT -->|"@Async (Virtual Threads) + Thymeleaf"| SMTP["JavaMailSender / Mock Logger"]
    FEAT -->|"Multipart I/O"| DISK["Local Storage (/uploads/feedback/**)"]
```

### Package-by-Feature Directory Layout

```text
backend/
├── pom.xml
└── src/
    ├── main/
    │   ├── java/com/parking_service/parking_service/
    │   │   ├── ParkingServiceApplication.java          # @EnableAsync, @ConfigurationPropertiesScan
    │   │   ├── common/
    │   │   │   ├── config/                             # SecurityConfig, WebMvcConfig, RedisConfig, AsyncConfig, AppProperties
    │   │   │   ├── web/                                # @FlexiblePayload ArgumentResolver, ApiResponse helpers, GlobalExceptionHandler
    │   │   │   ├── security/                           # StaffTokenFilter, CustomerTokenFilter, AuthPrincipal, RedisSessionService,
    │   │   │   │                                       # RedisOtpService, RedisRateLimiter, LegacyCompatiblePasswordEncoder, GoogleIdTokenService
    │   │   │   ├── mail/                               # MailService (@Async + Thymeleaf + mock fallback)
    │   │   │   └── validation/                         # VietnameseName, LicensePlate, InputPatterns (regex parity)
    │   │   ├── auth/                                   # StaffAuthController, CustomerAuthController, AuthService, DTO records
    │   │   ├── staff/                                  # StaffManagementController, StaffProfileController, StaffService, Staff, StaffRepository, StaffMapper
    │   │   ├── customer/                               # CustomerManagementController, CustomerPortalController, CustomerService, Customer, CustomerRepository, Specifications, Mapper
    │   │   ├── blacklist/                              # BlacklistController, PublicBlacklistController, BlacklistService, BlacklistEntry, BlacklistRepository, Mapper
    │   │   ├── feedback/                               # FeedbackController, FeedbackService, FeedbackStorageService, SupportCase, CaseAttachment, Repositories, Mapper
    │   │   ├── operationalexception/                   # OperationalExceptionController, OperationalExceptionService, OperationalException, Repository, Mapper
    │   │   ├── notification/                           # NotificationController, NotificationService, SystemNotification, Repository, Mapper
    │   │   ├── audit/                                  # AuditLogController, AuditLogService, AuditLog, AuditLogRepository, Specifications, Mapper
    │   │   ├── analytics/                              # AnalyticsController, AnalyticsService, AnalyticsRepository (native SQL), DTO records
    │   │   └── systemconfig/                           # SystemConfigController, SystemConfigService, SystemConfig, Repository
    │   └── resources/
    │       ├── application.yaml
    │       ├── application-dev.yaml
    │       ├── db/migration/
    │       │   ├── V1__baseline_schema.sql
    │       │   └── V2__allow_deleted_staff_status.sql
    │       └── templates/mail/
    │           ├── otp.html
    │           ├── notice.html
    │           ├── feedback-confirm.txt
    │           ├── feedback-processing.txt
    │           └── feedback-resolved.txt
    └── test/
        └── java/com/parking_service/parking_service/
            ├── support/                                # AbstractIntegrationTest (PostgreSQL + Redis Testcontainers / test slices)
            └── ...                                     # Per-feature MockMvc, DataJpa, and security integration tests
```

---

## 4. Maven Dependencies (`backend/pom.xml`) & Spring Boot 4.2.0 / Java 25 Considerations

### Target Dependencies

Add the following starters and libraries to [backend/pom.xml](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/backend/pom.xml) (maintaining `spring-boot-starter-parent` `4.2.0` and `<java.version>25</java.version>`):

| Category | Coordinates (`groupId:artifactId`) | Purpose |
| --- | --- | --- |
| **Web MVC** | `org.springframework.boot:spring-boot-starter-webmvc` (or `spring-boot-starter-web`) | REST controllers, Tomcat 11, multipart uploads, static `/uploads/**` resource serving. |
| **Validation** | `org.springframework.boot:spring-boot-starter-validation` | Jakarta Bean Validation (`@NotBlank`, `@Email`, `@Size`, custom plate/name validators). |
| **Persistence** | `org.springframework.boot:spring-boot-starter-data-jpa` | Hibernate ORM + Spring Data JPA repositories + `JpaSpecificationExecutor`. |
| **PostgreSQL** | `org.postgresql:postgresql` (`runtime`) | PostgreSQL JDBC driver. |
| **Migrations** | `org.springframework.boot:spring-boot-starter-flyway`, `org.flywaydb:flyway-database-postgresql` | Schema versioning (`V1`, `V2`) and PostgreSQL dialect support. |
| **Redis** | `org.springframework.boot:spring-boot-starter-data-redis` | `StringRedisTemplate` + Lettuce client for sessions, OTPs, nonces, online ZSET, and Lua rate limiting. |
| **Security & OAuth2** | `org.springframework.boot:spring-boot-starter-security`, `org.springframework.security:spring-security-oauth2-jose` | Filter chains, `@PreAuthorize`, `BCryptPasswordEncoder`, `NimbusJwtDecoder` for Google RS256 ID tokens. |
| **Email & Templates** | `org.springframework.boot:spring-boot-starter-mail`, `org.springframework.boot:spring-boot-starter-thymeleaf` | `JavaMailSender` + Thymeleaf HTML/text email rendering. |
| **Boilerplate / Codegen** | `org.projectlombok:lombok` (`<optional>true</optional>`), `org.projectlombok:lombok-mapstruct-binding` (`0.2.0`) | Entity/service/controller annotations (`@Getter`, `@Setter`, `@RequiredArgsConstructor`, `@Slf4j`); binding ensures MapStruct sees Lombok-generated accessors. |
| **Mapping** | `org.mapstruct:mapstruct` (`1.6.x`), `org.mapstruct:mapstruct-processor` (`provided` / compiler path) | Compile-time type-safe entity-to-record DTO mapping. |
| **Testing** | `org.springframework.boot:spring-boot-starter-test`, `org.springframework.security:spring-security-test`, `org.springframework.boot:spring-boot-testcontainers`, `org.testcontainers:postgresql` | Unit, `@WebMvcTest`, `@DataJpaTest`, and PostgreSQL/Redis integration tests. |

### Spring Boot 4.2.0 & Java 25 Verification Notes

1. **Modular Starters in Spring Boot 4**: Spring Boot 4.x modularizes starters (for example `spring-boot-starter-webmvc` and `spring-boot-starter-flyway`). Run `./mvnw dependency:tree` first in Phase 0/1 to verify exact starter artifact names resolved by `spring-boot-starter-parent:4.2.0`.
2. **Jackson 3 Package Namespace**: Spring Boot 4 uses **Jackson 3** (`tools.jackson.databind.*` for `ObjectMapper` / `JsonMapper`, while `@JsonProperty` / `@JsonInclude` remain in `com.fasterxml.jackson.annotation.*`). Keep custom serializers/converters aligned with Jackson 3.
3. **Jakarta EE 11**: Zero `javax.*` imports — use `jakarta.servlet.*`, `jakarta.persistence.*`, `jakarta.validation.*`, and `jakarta.mail.*`.
4. **Java 25 Annotation Processing & Virtual Threads**:
   - Configure `maven-compiler-plugin` with `<release>25</release>` and a **Java 25-compatible Lombok version** (`1.18.38+` / `1.18.42+`, as managed by Spring Boot `4.2.0` or pinned in `<properties>`).
   - Enforce strict `<annotationProcessorPaths>` ordering in `maven-compiler-plugin`:
     1. `org.projectlombok:lombok`
     2. `org.projectlombok:lombok-mapstruct-binding`
     3. `org.mapstruct:mapstruct-processor`
   - Exclude `org.projectlombok:lombok` in `spring-boot-maven-plugin` `<excludes>` so Lombok is never packaged into the executable JAR.
   - Enable virtual threads via `spring.threads.virtual.enabled=true`.

---

## 5. Security, Redis State Store & Rate Limiting Design

### Three Ordered `SecurityFilterChain` Beans

Preserve the exact 3-zone boundary from [ApiAuthFilter.java](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/src/java/filter/ApiAuthFilter.java) with stateless session creation (`SessionCreationPolicy.STATELESS`), CSRF disabled (token/API-first with `SameSite` cookies), and explicit CORS configuration:

1. **`@Order(1)` Public & Auth Chain**
   - Matches: `/api/v1/auth/**`, `/api/v1/public/**`, `/uploads/**`, and `OPTIONS /**`.
   - Access: `permitAll()`.
   - Note: `/api/v1/auth/customer/me` and `/api/v1/auth/staff/{logout,refresh}` live under `/api/v1/auth/**` and resolve tokens inside their handlers/services identically to the legacy servlets (returning `401` if invalid/missing, or `200` on staff logout even without a token).
2. **`@Order(2)` Customer Portal Chain**
   - Matches: `/api/v1/customer/**`.
   - Filter: `CustomerTokenAuthenticationFilter` (resolves `Authorization: Bearer` -> `SP_CUST_AUTH` cookie -> `?token=`).
   - Validates token in Redis (`sp:sess:cust:{token}`), slides 8h TTL, verifies customer exists and `status == ACTIVE`, sets `CustomerPrincipal(customerId)` with `ROLE_CUSTOMER`.
   - Strictly **rejects** staff `SP_AUTH` tokens; returns `401 {"success":false,"message":"Unauthorized"}` on failure.
3. **`@Order(3)` Staff & Internal Chain (Fail-Closed)**
   - Matches: `/api/v1/**` (all remaining API routes).
   - Filter: `StaffTokenAuthenticationFilter` (resolves `Authorization: Bearer` -> `SP_AUTH` cookie -> `?token=`).
   - Validates token in Redis (`sp:sess:staff:{token}`), refreshes 8h sliding TTL + updates `sp:staff:online` ZSET score, verifies staff `status == ACTIVE`, sets `StaffPrincipal(staffId, role)` with `ROLE_{ADMIN|MANAGER|STAFF|ATTENDANT}`.
   - Method-level RBAC enforced via `@EnableMethodSecurity` and `@PreAuthorize` matching every legacy `AuthUtils.requireRole(...)` rule.

### Login & Sliding Session Sequence

```mermaid
sequenceDiagram
    actor User as Staff / Customer
    participant API as AuthController
    participant Enc as LegacyCompatiblePasswordEncoder
    participant DB as PostgreSQL
    participant Redis as Redis Store

    User->>API: POST /api/v1/auth/{staff|customer}/login (JSON or form)
    API->>Redis: Eval Lua sliding-window rate limit (IP)
    alt Rate Limit Exceeded
        API-->>User: 429 {"success":false,"error":"RATE_LIMIT_EXCEEDED",...}
    else Allowed
        API->>DB: Lookup account & check status / locked_until
        API->>Enc: matches(rawPassword, storedHash)
        alt Valid & Legacy Format (PBKDF2 / SHA-256 / Plaintext)
            Enc-->>API: true
            API->>DB: Upgrade password_hash to BCrypt + reset failed_attempts
        end
        API->>Redis: SET sp:sess:{realm}:{token} (TTL 8h) + SADD idx + ZADD sp:staff:online
        API-->>User: 200 JSON + Set-Cookie SP_AUTH / SP_CUST_AUTH (HttpOnly)
    end
```

### Redis Key Schema

| Key Pattern | Redis Type | TTL / Expiry | Purpose & Legacy Equivalent |
| --- | --- | --- | --- |
| `sp:sess:staff:{token}` | `Hash` or JSON `String` | `8h` sliding (`EXPIRE` on every request) | Stores `{staffId, role}`. Replaces `SessionManager` + `TokenSessionStore`. |
| `sp:sess:staff:idx:{staffId}` | `Set` | `8h` (cleaned lazily) | Tracks all active tokens for a staff member so locking/deleting/password-reset can revoke all sessions immediately. |
| `sp:staff:online` | `ZSET` | Score = `nowEpochMs + 8h` | Replaces `SessionManager.isStaffOnline(id)` and `getOnlineStaffIds()`. Pruned by `ZREMRANGEBYSCORE` `< now`. |
| `sp:sess:cust:{token}` | `String` (`customerId`) | `8h` sliding (`EXPIRE` on every request) | Replaces `CustomerSessionManager` + `TokenSessionStore`. |
| `sp:sess:cust:idx:{customerId}` | `Set` | `8h` | Tracks active customer tokens for instant revocation when suspended/blacklisted. |
| `sp:otp:{scope}:{email}` | `String` (6-digit OTP) | `5m` (`app.auth.otp-ttl`) | Scopes: `reg`, `cust`, `staff`, `change-email:{old}:{new}`. Verified & deleted atomically (`GETDEL`). |
| `sp:oauth:nonce:{nonce}` | `String` (`"valid"`) | `10m` (`app.auth.nonce-ttl`) | Single-use Google OAuth state nonce (`GETDEL`). |
| `sp:reset:{scope}:{email}` | `String` (`resetToken`) | `10m` (`app.auth.reset-token-ttl`) | Verified without consumption during validation, deleted after password update. |
| `sp:rl:ip:{ip}` | `ZSET` (timestamps) | Window TTL | Sliding-window IP rate limiter executed via atomic Redis Lua script (`ZREMRANGEBYSCORE` + `ZCARD` + `ZADD` + `PEXPIRE`). |
| `sp:rl:email:{email}` | `ZSET` (timestamps) | Window TTL | Sliding-window per-email rate limiter using dynamic thresholds from `system_config` (10s local cache). |

### Custom `DelegatingPasswordEncoder` & Google ID Token Service

1. **`LegacyCompatiblePasswordEncoder implements PasswordEncoder`**
   - `encode(raw)`: Delegates to `BCryptPasswordEncoder(12)` (produces `{bcrypt}$2a$...` or standard `$2a$...` string).
   - `matches(raw, stored)`:
     1. `{bcrypt}...` or `$2a$`/`$2b$`/`$2y$` -> `BCryptPasswordEncoder`.
     2. `PBKDF2$iterations$salt$hash` -> `SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")` + `MessageDigest.isEqual` (exact parity with [PasswordUtils.java](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/src/java/utils/PasswordUtils.java)).
     3. 64-character hex string -> uppercase SHA-256 comparison.
     4. Fallback -> constant-time plaintext match (`MessageDigest.isEqual` on UTF-8 bytes) for legacy seed rows (`'987654'`).
   - `upgradeEncoding(stored)`: Returns `true` whenever `stored` is not already BCrypt; auth services re-encode and persist on successful login.
2. **`GoogleIdTokenService`**
   - Uses `NimbusJwtDecoder.withJwkSetUri("https://www.googleapis.com/oauth2/v3/certs").build()` (auto-caches JWKs).
   - Registers composite `OAuth2TokenValidator<Jwt>`:
     - Timestamp validator (`exp` / `nbf`).
     - Issuer validator: `https://accounts.google.com` or `accounts.google.com`.
     - Audience validator: equals configured `app.google.client-id`.
     - Claim validator: `email_verified == true` and non-blank `email`.
     - Optional `nonce` claim match when validating customer Google login.

---

## 6. Database, JPA Entities, Flyway & Query Strategy

### Flyway Migrations

- **`V1__baseline_schema.sql`**: Clean production DDL extracted from [MainParkingDB.sql](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/database/db/MainParkingDB.sql) (all 9 tables, indexes, and constraints; **omits** `DROP TABLE`/`DROP PROCEDURE`/`DROP VIEW`).
- **`V2__allow_deleted_staff_status.sql`**:
  ```sql
  ALTER TABLE staff DROP CONSTRAINT IF EXISTS CK_staff_status;
  ALTER TABLE staff ADD CONSTRAINT CK_staff_status
      CHECK (status IN ('ACTIVE', 'INACTIVE', 'LOCKED', 'DELETED'));
  ```
- **Configuration**: `spring.flyway.baseline-on-migrate=true` so existing seeded PostgreSQL databases adopt Flyway cleanly, and `spring.jpa.hibernate.ddl-auto=validate` so Hibernate verifies entity-schema alignment at startup.
- **Dev Seed Data**: Keep [MainParkingDB_SeedData.sql](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/database/db/MainParkingDB_SeedData.sql) runnable manually or mounted in a `dev`-only initialization script (`application-dev.yaml`).

### 9-Entity Refactoring Specification

All entities migrate from `javax.persistence.*` + `java.util.Date` to `jakarta.persistence.*` + `java.time.LocalDateTime`, with `FetchType.LAZY` on `@ManyToOne` associations.

**Lombok Conventions & JPA Safety Rules**:
- Use `@Getter`, `@Setter`, `@NoArgsConstructor`, `@AllArgsConstructor`, and `@Builder` on all 9 JPA entities, and `@RequiredArgsConstructor` + `@Slf4j` on Spring services, security filters, and controllers.
- **JPA safety rule**: Never use `@Data`, `@ToString` (without excluding lazy associations), or default `@EqualsAndHashCode` on `@Entity` classes; implement ID-based `equals`/`hashCode` (or `@EqualsAndHashCode(onlyExplicitlyIncluded = true)` with `@EqualsAndHashCode.Include` on the `@Id` field) to prevent accidental lazy-loading triggers and Hibernate proxy mismatches.

| Entity Class | Table | Key Field & Type Notes (`ddl-auto: validate` safe) |
| --- | --- | --- |
| `Customer` | `customer` | `customerId` (`Integer`, `IDENTITY`), `accountType` (`REGISTERED`/`GUEST`), `failedAttempts` (`Short` or `@Column(columnDefinition="smallint")`), `lockedUntil` (`LocalDateTime`). |
| `Staff` | `staff` | `staffId` (`Short` or `Integer` mapped to `smallint`), `failedAttempts` (`smallint`), `role` (`ADMIN`/`MANAGER`/`STAFF`/`ATTENDANT`), `status` (`ACTIVE`/`INACTIVE`/`LOCKED`/`DELETED`). |
| `OperationalException` | `operational_exception` | `exceptionId`, `retryCount` (`smallint`), `createdByStaff` & `handledByStaff` (`@ManyToOne(fetch = LAZY)`), retain derived helper methods (`getCustomerName()`, `getCustomerEmail()`, `getLicensePlate()`) in mapper/entity. |
| `SupportCase` | `support_case` | `caseId`, `caseCategory` (`FEEDBACK`), `customer` & `handledByStaff` (`LAZY`), `@OneToMany attachments`. |
| `CaseAttachment` | `case_attachment` | `attachmentId`, `supportCase` (`LAZY`, FK `case_id`), `fileName`, `filePath`, `fileType`, `fileSizeBytes`, `uploadedAt`. |
| `BlacklistEntry` | `blacklist_entry` | `blacklistId`, `entryType` (`MANUAL`/`REPORTED`), `status` (`PENDING_REVIEW`/`ACTIVE`/`REJECTED`/`REVOKED`), `customer`, `reportedByStaff`, `reviewedByStaff` (`LAZY`). |
| `AuditLog` | `audit_log` | `auditId`, `staff` (`LAZY`, FK `staff_id`), `action`, `targetType`, `targetId`, `detail`, `createdAt`. |
| `SystemConfig` | `system_config` | `configKey` (`@Id`), `configValue`, `updatedAt`. |
| `SystemNotification` | `system_notification` | `notificationId`, `targetRole` (`USER`/`ALL`/`STAFF`/`MANAGER`/`ADMIN`), `customer`, `staff` (`LAZY`), `isRead`, `createdAt`. |

### Repository & Query Strategy

- **Spring Data JPA + `JpaSpecificationExecutor`**: Replaces all legacy Criteria API code in `CustomerJpaController`, `FeedbackJpaController`, `AuditlogJpaController`, and `RefundexceptionJpaController`. Use `@EntityGraph(attributePaths = ...)` on directory queries to eliminate N+1 selects.
- **PostgreSQL Native Query Repositories**:
  - `BlacklistRepositoryCustom` / native queries: Retains plate normalization (`UPPER(REPLACE(REPLACE(REPLACE(BTRIM(...), '-', ''), ' ', ''), '.', ''))`), `SELECT ... FOR UPDATE OF b` row locking on review/delete, and `uq_bl_*` / SQLState `23505` duplicate detection (`DataIntegrityViolationException`).
  - `AnalyticsRepository`: Executes the read-only native PostgreSQL queries from [AnalyticsJpaController.java](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/src/java/dao/AnalyticsJpaController.java) (`COUNT` totals, `UNION ALL` audit_log + system_notification + customer activity feed with `TO_CHAR` and `LIMIT`).
- **Declarative Transactions**: `@Transactional` / `@Transactional(readOnly = true)` on service methods replaces all manual `EntityManager` and `rollbackIfActive` handling.

---

## 7. Complete API Endpoint Mapping & Compatibility Matrix

### `@FlexiblePayload` & Serialization Compatibility

1. **Dual Payload Binding (`@FlexiblePayload`)**:
   - The React frontend uses `fetch` with JSON in some views and [postForm.ts](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/frontend/src/hooks/postForm.ts) (`application/x-www-form-urlencoded`) across 8+ admin pages, including `PUT` and `DELETE` requests (which Tomcat/Servlet containers do not expose via `getParameter()`).
   - Implement a custom `HandlerMethodArgumentResolver` (`FlexiblePayloadArgumentResolver`) that:
     - Inspects `Content-Type`: if `application/json`, parses body via Jackson 3 `ObjectMapper`; if `application/x-www-form-urlencoded` (on `POST`, `PUT`, `DELETE`, `PATCH`), parses raw body with `UriComponentsBuilder` / `URLDecoder` and merges query parameters; otherwise binds query/form parameters.
     - Binds directly into immutable **Java Record** DTOs and triggers Jakarta `Validator` (throwing `MethodArgumentNotValidException` / `ConstraintViolationException` handled by `@RestControllerAdvice`).
2. **JSON Envelope & Field Naming Parity**:
   - Preserve exact legacy field names per endpoint (`access_token`, `reset_token`, `staff_id`, `create_at` in `/api/v1/staff` list, `refund_exception_id` in `/api/v1/refund-exceptions`, `customerId` in customer payloads, `totalServed` in `/api/v1/reports`).
   - Preserve exact date formats: `"yyyy-MM-dd HH:mm:ss"` for directory tables (`staff`, `customers`, `feedback`, `audit-logs`), ISO UTC `"yyyy-MM-dd'T'HH:mm:ss.SSS'Z'"` for notifications, and `Date.toString()` / ISO compatibility where parsed by existing frontend components.
   - Preserve legacy HTTP quirk on OTP send failures where needed, or verify frontend checks on `res.ok` + `json.success`. (Specifically audit `CustomerAuthAPIController` lines 308 & 412 and `AuditLogController` conditional array vs `{items, ...}` envelope when `!paginate`.)

### Complete Endpoint Migration Matrix (All 22 Servlets)

| Legacy Servlet | HTTP & Path | Auth / Roles | Target Spring Controller (`Module`) | Key Compatibility Notes |
| --- | --- | --- | --- | --- |
| `LoginAPIController` | `POST /api/v1/auth/staff/login` | Public (IP Rate Limit) | `StaffAuthController` (`auth`) | JSON/form `name` + `password`; sets `SP_AUTH` (`SameSite=Strict`), records `LOGIN` / `LOGIN_FAILED` / `LOGIN_LOCKED` / `LOGIN_BLOCKED` audit logs. |
| `GoogleLoginAPIController` | `GET, POST /api/v1/auth/staff/google` | Public | `StaffAuthController` (`auth`) | `GET` returns `{enabled, clientId}`; `POST` verifies Google ID token via `NimbusJwtDecoder`, sets `SP_AUTH` (`SameSite=Lax`). |
| `LogoutAPIController` | `POST /api/v1/auth/staff/logout` | Public (token optional) | `StaffAuthController` (`auth`) | Revokes Redis token, removes from online ZSET, audits `LOGOUT`, clears `SP_AUTH` (`Max-Age=0`). |
| `TokenRefreshController` | `POST /api/v1/auth/staff/refresh` | Token (`SP_AUTH`) | `StaffAuthController` (`auth`) | Rotates opaque token in Redis, returns `{success:true, access_token, staff_id}` + updated `SP_AUTH` cookie. |
| `ForgotPasswordController` | `POST /api/v1/auth/staff/forgot-password` | Public | `StaffAuthController` (`auth`) | Validates `name` + `email` against active staff, stores 6-digit OTP in Redis (`5m`), sends `@Async` Thymeleaf email. |
| `VerifyOtpController` | `POST /api/v1/auth/staff/verify-otp` | Public | `StaffAuthController` (`auth`) | Verifies OTP in Redis (`GETDEL`), issues `reset_token` (`10m` TTL). |
| `ResetPasswordController` | `POST /api/v1/auth/staff/reset-password` | Public | `StaffAuthController` (`auth`) | Verifies `reset_token`, updates BCrypt password (blocking `protected-super-admins`), invalidates `reset_token` & active staff sessions. |
| `CustomerAuthAPIController` | `GET /api/v1/auth/customer/{google,nonce,me}` | Public (`me` checks `SP_CUST_AUTH`) | `CustomerAuthController` (`auth`) | `nonce` stored in Redis (`10m`); `me` touches token TTL and returns `{success:true, customer}`. |
| `CustomerAuthAPIController` | `POST /api/v1/auth/customer/{login,register,register/otp,google,forgot-password,verify-otp,reset-password,logout}` | Public (IP Rate Limit on auth/OTP) | `CustomerAuthController` (`auth`) | Sets `SP_CUST_AUTH`; JIT Google registration with `nonce` check; lockout & `outstandingFeeBlocked:false` payload parity. |
| `CustomerPortalController` | `GET, PUT /api/v1/customer/profile`, `POST /api/v1/customer/profile/email-otp`, `PUT /api/v1/customer/password` | `ROLE_CUSTOMER` (`SP_CUST_AUTH`) | `CustomerPortalController` (`customer`) | Email change requires OTP verified against `change-email:{old}:{new}`; password change validates `oldPassword` and upgrades hash to BCrypt. |
| `ProfileController` | `GET, PUT /api/v1/me/profile`, `PUT /api/v1/me/password` | Any Staff (`SP_AUTH`) | `StaffProfileController` (`staff`) | Updates own email/phone with uniqueness check; changes password (honoring `protected-super-admins` guard). |
| `StaffManagementController` | `GET, POST /api/v1/staff`, `PUT, DELETE /api/v1/staff/{id}`, `POST /api/v1/staff/{id}/{lock,role}` | `ROLE_ADMIN` | `StaffManagementController` (`staff`) | Preserves `loginsToday`, `is_online` (from Redis `sp:staff:online`), online concurrency guard (`409`), peer/self-admin guards (`403`/`400`), soft-delete `DELETED` (V2 migration), and async lock/removal emails. |
| `CustomerManagementController` | `GET /api/v1/customers`, `GET /api/v1/customers/{id}` | `ADMIN, MANAGER, STAFF, ATTENDANT` | `CustomerManagementController` (`customer`) | Paginated directory (`q`, `status`, `startDate`, `endDate`) + detail view. |
| `CustomerManagementController` | `PUT /api/v1/customers/{id}/status`, `POST /api/v1/customers/{id}/blacklist` | `ADMIN, MANAGER` | `CustomerManagementController` (`customer`) | Updates status (clears lockouts on `ACTIVE`), or blacklists + sets `SUSPENDED` + revokes active customer tokens in Redis. |
| `BlacklistCheckController` | `POST /api/v1/public/blacklist-check` | Public (`Cache-Control: no-store`) | `PublicBlacklistController` (`blacklist`) | Checks email and normalized license plate, returning `emailDetails`/`licensePlateDetails` with configured `supportPhone`. |
| `BlacklistController` | `GET, POST /api/v1/blacklist`, `PUT, DELETE /api/v1/blacklist/{id}`, `GET, POST /api/v1/blacklist-reports`, `POST /api/v1/blacklist-reports/{id}/{approve,reject}` | All Staff (read/create report); `ADMIN, MANAGER` (review & direct mutations) | `BlacklistController` (`blacklist`) | Preserves all `errorCode` keys (`DUPLICATE_IDENTIFIER`, `DUPLICATE_PENDING_REPORT`, `REVIEWER_REQUIRED`, etc.) and `audit_log` writes. |
| `FeedbackAPIController` | `POST /api/v1/public/feedback`, `GET, POST /api/v1/customer/feedback`, `GET /api/v1/feedback`, `POST /api/v1/feedback/{id}/{acknowledge,resolve}` | Public / `ROLE_CUSTOMER` / `ADMIN, MANAGER, STAFF` | `FeedbackController` (`feedback`) | Multipart uploads saved via `FeedbackStorageService`; dynamic max size/count from `system_config`; `@Async` confirmation, processing, and resolution emails. |
| `RefundExceptionController` | `GET, POST /api/v1/refund-exceptions`, `GET /api/v1/refund-exceptions/{id}`, `POST /api/v1/refund-exceptions/{id}/{action}` | `ADMIN, MANAGER` | `OperationalExceptionController` (`operationalexception`) | Supports conditional paginated/unpaginated GET, detail + `RefundException` audit timeline, and all 11 workflow state transitions (`acknowledge`, `approve`, `start`, `hold`, `escalate`, `retry` max 3, `resolve`, `fail`, `cancel`, `reopen`). |
| `NotificationAPIController` | `GET /api/v1/customer/notifications`, `POST /api/v1/customer/notifications/{read-all,{id}/read}` | `ROLE_CUSTOMER` | `NotificationController` (`notification`) | Respects `CK_sn_target` rule (`target_role = 'USER'` for `is_read` mutations). |
| `NotificationAPIController` | `GET /api/v1/me/notifications`, `POST /api/v1/me/notifications/{read-all,{id}/read}`, `POST /api/v1/notifications` | Any Staff (`me/*`); `ADMIN, MANAGER, STAFF` (create) | `NotificationController` (`notification`) | Role-filtered feed (`ALL`, `ADMIN`, or `STAFF`/`MANAGER`) and announcement creation. |
| `SystemConfigController` | `GET /api/v1/public/config`, `GET, PUT /api/v1/system-config` | Public (`public/config`); `ADMIN, MANAGER` (GET); `ADMIN` (PUT) | `SystemConfigController` (`systemconfig`) | Filters sensitive keys (`password`, `secret`, `token`, `api_key`, `connection`), validates attachment bounds, and audits `CONFIG_UPDATE`. |
| `AuditLogController` | `GET /api/v1/audit-logs` | `ROLE_ADMIN` | `AuditLogController` (`audit`) | Supports `page`, `pageSize`, `q`, `actorQuery`, `action`, `targetQuery`, `detailQuery`, `startDate`, `endDate`, `sortKey`, `sortDir`; returns paginated envelope when paging/search params are present or raw array otherwise. |
| `StaffDashboardController`, `ReportController`, `AnalyticsFilterController` | `GET /api/v1/dashboard/staff`, `GET /api/v1/reports`, `GET /api/v1/reports/filters` | `ADMIN, MANAGER, STAFF, ATTENDANT` (dashboard); `ADMIN, MANAGER` (reports & filters) | `AnalyticsController` (`analytics`) | Preserves `TimeMetricRow` (`period`, `date`, `month`, `count`), null-to-empty string/zero BigDecimal serialization, and `totalServed` alias. |

---

## 8. Email (Thymeleaf + `@Async`), File Upload Storage & Configuration

### Email Migration (`storage/smtp/` -> Thymeleaf + `JavaMailSender`)

| Legacy Template / Method | Target Thymeleaf Template | Dispatch Behavior |
| --- | --- | --- |
| `storage/smtp/otp.html` + `otp.*` keys | `templates/mail/otp.html` | Rendered via `SpringTemplateEngine`; supports teal theme, 4 scopes (`staff_reset`, `customer_reset`, `register`, `email_change`). |
| `storage/smtp/notice.html` + `notice.*` keys | `templates/mail/notice.html` | Rendered via `SpringTemplateEngine`; supports `alert` (staff removal) and `amber` (staff lock) palettes. |
| `storage/smtp/plain_text.txt` + `feedback.*` keys | `templates/mail/feedback-confirm.txt`, `feedback-processing.txt`, `feedback-resolved.txt` | Plain-text `MimeMessageHelper` supporting attachment file bytes loaded from `FeedbackStorageService` on confirmation emails. |
| `EmailService` mock mode & `new Thread(...)` | `MailService` (`@Async("virtualThreadExecutor")`) | Automatically logs email/OTP to SLF4J when `app.mail.mock=true` or `spring.mail.username`/`password` are blank; dispatches non-blocking on Java 25 Virtual Threads. |

### Multipart File Storage (`FeedbackStorageService`)

- **Upload Location**: Configurable via `app.storage.upload-dir` (default `./uploads`, with feedback attachments under `${app.storage.upload-dir}/feedback/{caseId}/`). Existing files in [web/uploads/feedback/](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/web/uploads/feedback/) are copied here during cutover.
- **Validation**: Reads `FEEDBACK_ATTACHMENT_MAX_SIZE_MB` and `FEEDBACK_ATTACHMENT_MAX_COUNT` from `SystemConfigService` (clamped `1..100` MB and `1..20` files), sanitizes filenames, generates UUID names, and stores relative `/uploads/feedback/{id}/{uuid}_{name}` paths in `case_attachment.file_path`.
- **Serving**: `WebMvcConfigurer.addResourceHandlers` maps `/uploads/**` -> `file:${app.storage.upload-dir}/` so existing attachment URLs work seamlessly.

### `application.yaml` Blueprint

```yaml
spring:
  application:
    name: parking_service
  threads:
    virtual:
      enabled: true
  datasource:
    url: ${DB_URL:jdbc:postgresql://localhost:5432/mainparkingdb}
    username: ${DB_USER:postgres}
    password: ${DB_PASSWORD:12345}
  jpa:
    open-in-view: false
    hibernate:
      ddl-auto: validate
    properties:
      hibernate:
        jdbc.time_zone: UTC
  flyway:
    enabled: true
    baseline-on-migrate: true
    locations: classpath:db/migration
  data:
    redis:
      host: ${REDIS_HOST:localhost}
      port: ${REDIS_PORT:6379}
      password: ${REDIS_PASSWORD:}
  servlet:
    multipart:
      max-file-size: 100MB
      max-request-size: 150MB
  mail:
    host: ${SMARTPARKING_SMTP_HOST:smtp.gmail.com}
    port: ${SMARTPARKING_SMTP_PORT:587}
    username: ${SMARTPARKING_SMTP_USERNAME:}
    password: ${SMARTPARKING_SMTP_APP_PASSWORD:}
    properties:
      mail.smtp.auth: true
      mail.smtp.starttls.enable: true
      mail.smtp.starttls.required: true

server:
  port: 8080

app:
  cors:
    allowed-origins:
      - http://localhost:5173
  google:
    client-id: ${SMARTPARKING_GOOGLE_CLIENT_ID:232578493803-jubam1vhj061gfp6bj0al6h9qehdbfqa.apps.googleusercontent.com}
  auth:
    session-ttl: 8h
    otp-ttl: 5m
    reset-token-ttl: 10m
    nonce-ttl: 10m
    cookie-secure: false
  security:
    protected-super-admins:
      - quocbaophuong@gmail.com
      - quocbaophulong@gmail.com
  support:
    phone: "0813583888"
  storage:
    upload-dir: ${SMARTPARKING_UPLOAD_DIR:./uploads}
  mail:
    from-name: ${SMARTPARKING_SMTP_FROM_NAME:SmartParking Support}
    mock: ${SMARTPARKING_SMTP_USE_MOCK:false}
```

---

## 9. Frontend Cutover & Minimal Changes

Because strict drop-in API compatibility is preserved, **no changes** are required in [endpoints.ts](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/frontend/src/api/endpoints.ts), [postForm.ts](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/frontend/src/hooks/postForm.ts), [useAuth.ts](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/frontend/src/hooks/useAuth.ts), [useCustomerAuth.ts](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/frontend/src/hooks/useCustomerAuth.ts), or any React page component.

Only [frontend/vite.config.ts](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/frontend/vite.config.ts) needs updating to drop the `/Parking_Slot` Tomcat context path:
- Update `/api` proxy `target` from `http://127.0.0.1:8080/Parking_Slot` to `http://127.0.0.1:8080`.
- Update `/uploads` proxy `target` from `http://127.0.0.1:8080/Parking_Slot` to `http://127.0.0.1:8080`.
- Remove the legacy `/Parking_Slot` proxy block once cutover is complete.
- Configure Spring Security CORS with `allowCredentials(true)` and explicit `allowedOriginPatterns` (`http://localhost:5173`) instead of wildcard `*` so `HttpOnly` cookies work cleanly across dev origins.

---

## 10. Phased Implementation Roadmap (7 Phases)

| Phase | Scope & Deliverables | Exit Criteria |
| --- | --- | --- |
| **Phase 0: Pre-Flight & Toolchain** | Verify local Java 25 JDK, `./mvnw`, PostgreSQL (`mainparkingdb`), and Redis (`localhost:6379`) availability; validate Spring Boot `4.2.0` starter coordinates with `./mvnw dependency:tree`. | `./mvnw test` passes on empty scaffold; PostgreSQL + Redis reachable. |
| **Phase 1: Core Foundation & Flyway** | Update [backend/pom.xml](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/backend/pom.xml); write `application.yaml` & `AppProperties`; add Flyway `V1__baseline_schema.sql` & `V2__allow_deleted_staff_status.sql`; implement `GlobalExceptionHandler`, `@FlexiblePayload` resolver, and `WebMvcConfig` (`/uploads/**` + CORS). | App boots against PostgreSQL; Flyway `V1` & `V2` apply cleanly. |
| **Phase 2: Persistence & Mappers** | Implement all 9 Jakarta JPA entities, Spring Data repositories, `JpaSpecificationExecutor` specs, PostgreSQL native queries (`BlacklistRepository`, `AnalyticsRepository`), and MapStruct mappers. | Hibernate `ddl-auto: validate` passes at startup; `@DataJpaTest` passes. |
| **Phase 3: Redis & Dual-Realm Security** | Implement `RedisSessionService`, `RedisOtpService`, `RedisRateLimiter` (Lua), `LegacyCompatiblePasswordEncoder`, `GoogleIdTokenService` (`NimbusJwtDecoder`), `StaffTokenAuthenticationFilter`, `CustomerTokenAuthenticationFilter`, and 3 `SecurityFilterChain` beans. | Security slice tests verify `401`/`403` realm isolation, token rotation, PBKDF2/plaintext-to-BCrypt upgrade, and `429` rate limits. |
| **Phase 4: Async Mail & File Storage** | Migrate `storage/smtp/` templates to `templates/mail/`; implement `MailService` (`@Async` Virtual Threads + mock fallback) and `FeedbackStorageService`; migrate `web/uploads/feedback/*` into configured upload root. | Mock and SMTP mail tests pass; multipart upload & `/uploads/**` GET verified. |
| **Phase 5: Feature Modules & Controllers** | Migrate all 22 servlets by dependency order: (1) `systemconfig` & `audit`, (2) `auth` (staff + customer), (3) `staff` & `customer`, (4) `blacklist` & public check, (5) `feedback`, (6) `operationalexception`, (7) `notification`, (8) `analytics`. | All endpoints compile and pass `@WebMvcTest` contract checks. |
| **Phase 6: Verification & Frontend Cutover** | Port the 5 legacy tests (`src/java/test/*`) to Spring Boot tests; update `frontend/vite.config.ts`; run full end-to-end verification of React UI against Spring Boot (`localhost:8080`). | All unit/integration tests green; manual + automated UI smoke suite passes. |
7| **Phase 7: Legacy Archival into `Old Backend/`** | Move the legacy Java EE / Ant / Tomcat backend (`src/`, `web/`, `storage/`, `build.xml`, `nbproject/`, `lib/`, `Parking_Slot.iml`, and local `build/` / `temp_classes/` if present) into [Old Backend/](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/Old%20Backend/) via `git mv`; update `.gitignore` and root `README.md`. | Clean root running solely on `backend/` + `frontend/`, with legacy backend preserved under `Old Backend/`. |

### Phase 7 Archival Specification (`Old Backend/`)

After Phase 6 cutover verification passes:

1. **Prerequisites Before Moving**:
   - Confirm `web/uploads/feedback/**` has been copied into the Spring Boot `app.storage.upload-dir` (`./uploads/feedback/`).
   - Confirm `storage/smtp/*` templates and `messages.properties` have been migrated to `backend/src/main/resources/templates/mail/`.
   - Confirm all Phase 6 end-to-end checks pass against `backend/` without running Tomcat.
2. **Move into `Old Backend/` (preserving Git history via `git mv`)**:
   - Tracked legacy artifacts: `src/`, `web/`, `storage/`, `build.xml`, `nbproject/`, `lib/`, `Parking_Slot.iml`.
   - Local/untracked build output (move or clean if present): `build/`, `temp_classes/`.
   - Update `.gitignore` if needed so `Old Backend/build/` and `Old Backend/temp_classes/` remain ignored.
3. **Retain at Repository Root**:
   - `backend/` (Spring Boot service), `frontend/` (React + Vite), `database/` (SQL scripts & schema docs), `docs/` (documentation & refactor plan), `Old Backend/` (archived legacy backend), `.gitignore`, and `README.md`.

---

## 11. Verification & Testing Strategy

### Porting Existing Legacy Tests (`src/java/test/`)

| Legacy Test | Target Spring Boot Test | Scope |
| --- | --- | --- |
| `AnalyticsFilterTest` | `AnalyticsServiceTest` (JUnit 5) | Date defaults, `allTimes` bounds, invalid `YYYY-MM-DD` rejection. |
| `AnalyticsReadModelIntegrationTest` | `AnalyticsIntegrationTest` (`@SpringBootTest` + Testcontainers) | System totals, operational signals, `UNION ALL` recent activities, report comparison modes. |
| `AuditLogDaoTest` | `AuditLogRepositoryTest` (`@DataJpaTest`) | Specification filtering (`actorQuery`, `action`, `targetQuery`, `detailQuery`, date range) and dynamic sorting. |
| `BlacklistAccountGateIntegrationTest` | `BlacklistIntegrationTest` (`@SpringBootTest`) | Duplicate active email/plate checks (`23505`), `FOR UPDATE` report approval/rejection, public plate normalization check. |
| `SystemConfigDaoTest` | `SystemConfigControllerTest` (`@WebMvcTest` + `@DataJpaTest`) | Public vs admin config filtering, sensitive key protection, bounded attachment config updates. |

### End-to-End Cutover Checklist

- [ ] **Token & Cookie Parity**: Verify `Authorization: Bearer`, `SP_AUTH` / `SP_CUST_AUTH` cookies, and `?token=` query parameter across both realms; verify staff tokens are rejected (`401`) on `/api/v1/customer/**` and vice versa.
- [ ] **Dual Input Formats**: Verify `POST`, `PUT`, and `DELETE` endpoints accept both `application/json` and `application/x-www-form-urlencoded` (`postForm.ts`).
- [ ] **Password & Google Auth**: Verify login with seeded BCrypt/PBKDF2/plaintext customer `'987654'` passwords and confirm transparent BCrypt upgrade in DB; verify Google Sign-In + single-use customer OAuth `nonce` replay rejection.
- [ ] **Staff Concurrency & Soft-Delete**: Verify online staff edit guard (`409` via Redis `sp:staff:online`), peer/self-admin protections, and soft-delete persisting `status = 'DELETED'`.
- [ ] **Rate Limiting, Uploads & Email**: Verify `429 RATE_LIMIT_EXCEEDED` via Redis Lua limiter, multipart feedback attachment upload + `/uploads/feedback/...` retrieval, and `@Async` email dispatch (both mock log mode and SMTP).

---

## 12. Risk Register & Rollback Plan

| Risk | Likelihood / Impact | Mitigation |
| --- | --- | --- |
| **Spring Boot 4.2.0 / Jackson 3 / Lombok + MapStruct compatibility on Java 25** | Medium / High | Validate starter coordinates and the `lombok` -> `lombok-mapstruct-binding` -> `mapstruct-processor` compiler pipeline in Phase 0 (`./mvnw dependency:tree` + sample entity/mapper compile) before bulk migration. |
| **PostgreSQL `SMALLINT` vs Hibernate type validation (`ddl-auto: validate`)** | High / Medium | Explicitly type `staff_id`, `failed_attempts`, `retry_count`, and `handled_by_staff_id` as `Short` or `@Column(columnDefinition = "smallint")` and verify via `@DataJpaTest` against PostgreSQL. |
| **Form-urlencoded payloads on `PUT` / `DELETE`** (`postForm.ts` & admin pages) | Medium / High | Implement `FlexiblePayloadArgumentResolver` reading the raw stream on `PUT`/`DELETE` rather than relying on `HttpServletRequest.getParameter()`. |
| **Redis unavailability** | Low / High | Run Redis locally via Docker/service in dev & prod; configure sensible Lettuce timeouts and health indicator (`/actuator/health` or startup check) and clear `503` handling if session store is unreachable. |
| **Dual-realm cookie collision (`SP_AUTH` vs `SP_CUST_AUTH`)** | Low / Medium | Keep cookie names and Redis key prefixes (`sp:sess:staff:` vs `sp:sess:cust:`) strictly isolated across `@Order(2)` and `@Order(3)` filter chains. |

### Rollback Plan

During Phase 6 cutover, the legacy Tomcat `/Parking_Slot` backend (`src/` + `web/`) and database schema remain intact (Flyway `V2` only widens `CK_staff_status` without breaking legacy reads/writes, and passwords upgraded to BCrypt on Spring Boot login are **only** compatible with Spring Boot — therefore, **keep a DB backup before cutover testing** or test against a cloned `mainparkingdb`). If critical issues arise during cutover, revert the 2-line proxy change in [frontend/vite.config.ts](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/frontend/vite.config.ts) back to `http://127.0.0.1:8080/Parking_Slot` and stop the Spring Boot process.

Even after Phase 7 archival, the complete legacy backend remains preserved inside [Old Backend/](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/Old%20Backend/) (rather than deleted), allowing quick reference or restoration if needed.
