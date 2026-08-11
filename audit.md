# SmartParking Project Audit

Date: 2026-08-07
Project audited: `F:\.JohanKM\Documents\JavaProjects\Parking_Slot`
Artifact location: outside the project tree, so no project source files were edited.

## Scope

This was a static and light tooling review of the Java Servlet/JPA backend, SQL Server schema, React/Vite frontend, routing/auth model, and build/dependency setup. I did not run backend builds or database migrations because those can write build artifacts or alter data. I did run frontend lint and TypeScript no-emit checks.

Existing uncommitted project changes were present before the audit:

- `Parking_Slot.iml`
- `SmartParking/src/pages/admin/SystemConfigPage.tsx`
- `build.xml`

## Verification Performed

- Listed project structure and source files with `rg --files`.
- Reviewed backend auth, session, booking, payment, QR, monthly pass, and config code.
- Reviewed frontend routing, auth hooks, API wrapper, and lint warning locations.
- Reviewed SQL schema constraints and seed data.
- Ran `npm.cmd --prefix SmartParking run lint`.
- Ran `npx.cmd --prefix SmartParking tsc -p SmartParking\tsconfig.app.json --noEmit`.

Results:

- TypeScript no-emit check passed.
- Oxlint passed with warnings only.
- No project files were intentionally modified.

## Priority Findings

### Critical: JPA Can Recreate the Database Schema on Startup

`src/conf/persistence.xml:11` sets:

```xml
<property name="javax.persistence.schema-generation.database.action" value="create"/>
```

This is dangerous outside a disposable dev database. Depending on provider behavior and deployment path, application startup can create or recreate schema objects and cause data loss. The same file also embeds `sa` credentials and password `12345` at `src/conf/persistence.xml:7-10`.

Recommendation:

- Change schema generation to `none` for normal application runtime.
- Move database connection settings into environment variables or container-managed datasource config.
- Use a least-privilege database user instead of `sa`.

### Critical: Hardcoded Secrets and Credentials Are Committed

`src/java/utils/ParkingConstants.java` contains:

- SQL Server username/password at lines 61-65.
- A Gemini API key at line 93.
- VNPay sandbox merchant credentials and HMAC secret at lines 180-184.

Even if some values are sandbox or demo-only, committed secrets train the project toward unsafe deployment practice and may need rotation if this repository has been shared.

Recommendation:

- Remove secrets from source and load them from environment variables, JNDI, or a secrets manager.
- Rotate the Gemini key and VNPay secret if there is any chance they were real or exposed.
- Keep only non-secret public identifiers in version control.

### High: API Auth Filter Exempts Broad URL Families

`src/java/filter/ApiAuthFilter.java:73-91` marks whole endpoint families as public, including:

- `/api/v1/monthly-pass/`
- `/api/v1/payment/`
- `/api/v1/ticket/`
- `/api/v1/assistant/`

This makes security depend entirely on each controller implementing correct authorization. Several controllers do not fully do that.

Recommendation:

- Make the default behavior authenticated.
- Allowlist exact public endpoints and methods instead of broad `path.contains(...)` checks.
- Put role checks into a shared helper so controllers cannot accidentally drift.

### High: Ticket QR Details Are Publicly Enumerable by `ticketId`

`TicketQRController` is mapped at `src/java/controller/TicketQRController.java:21` and its `doGet` reads only a `ticketId` parameter at lines 37-57. It returns QR text, booking ID, customer name, license plate, target time, departure time, and status at lines 68-75, with no staff/customer ownership check.

Impact:

- Anyone who can guess or enumerate ticket IDs can retrieve personal and operational ticket data.
- The returned `qrText` may be enough to attempt QR-based actions elsewhere.

Recommendation:

- Require either staff auth or a customer ownership/proof token.
- Avoid returning full QR text unless the requester is authorized to view it.
- Use unguessable public lookup tokens if customer self-service needs public QR retrieval.

### High: Mock Payment Confirmation and Cancellation Trust Only `txnRef`

`PaymentController` keeps mock VNPay enabled via `USE_MOCK_VNPAY = true` at `src/java/controller/PaymentController.java:56`. `/confirm` and `/cancel` are routed publicly at lines 107-112, and both operations rely on a `txnRef` parameter only. `handleConfirm` creates a paid ticket from that ref at lines 417-441. `handleCancelPayment` starts similarly at lines 450-465.

Impact:

- A leaked or guessed transaction reference can confirm or cancel a booking without proving ownership.
- Mock behavior may accidentally remain enabled in a production-like deployment.

Recommendation:

- Gate mock payment endpoints behind a dev profile/config flag that defaults off.
- Require a signed one-time payment token or customer ownership proof for confirmation/cancellation.
- Expire and single-use mock transaction references.

### High: Monthly Pass "Administrative" Actions Accept Any Staff Session

`MonthlyPassAPIController` uses `isStaffAuthenticated(...)` for administrative endpoints. That helper only checks that a valid staff token exists and does not validate role (`src/java/controller/MonthlyPassAPIController.java:627-649`).

Affected areas:

- `/all-plans` at lines 79-87.
- `/all` at lines 116-122.
- plan creation at lines 463-488.
- plan update at lines 495-523.
- staff issuance at lines 529-560.

The frontend route for monthly pass management also allows `staff` (`SmartParking/src/App.tsx:229-233`), which may be intentional for viewing, but it conflicts with backend messages saying "Administrative privilege required."

Recommendation:

- Decide exact roles for view, issue, deactivate, and plan-management actions.
- Enforce those roles in the backend, not only in route rendering.
- Split staff-readable endpoints from admin/manager mutation endpoints.

### High: Client-Side Auth State Can Claim Authentication Without a Token

`useAuth` treats a parsed `sp_session.authenticated` flag as enough to set `isAuthenticated` if a role is present (`SmartParking/src/hooks/useAuth.ts:79-90`). The role itself is loaded from local/session storage at lines 60-77.

Impact:

- A user can manipulate local storage to render protected frontend pages even without a valid backend token.
- Backend endpoints still reject protected API calls, but the UI can expose screens, workflows, and assumptions that should not render.

Recommendation:

- Base frontend authenticated state on a valid token/cookie only.
- Treat role values from storage as display hints until `/me` or a lightweight auth-check endpoint confirms them.
- Keep backend authorization as the source of truth.

### High: Session Tokens Are In-Memory Only

Staff sessions use a static `ConcurrentHashMap` (`src/java/utils/SessionManager.java:18-19`) and customer sessions do the same (`src/java/utils/CustomerSessionManager.java:17-18`).

Impact:

- Server restart logs out every user.
- Multi-node deployment will fail unless sticky sessions are guaranteed.
- There is no central revocation/audit state after JVM loss.

Recommendation:

- Store sessions in the database or Redis with TTL.
- Consider opaque server-side tokens with hashed token storage, or signed JWTs plus refresh-token rotation.

### Medium: Tokens Are Stored in JavaScript-Readable Browser Storage

Staff auth reads tokens from cookies, localStorage, sessionStorage, and `sp_session` (`SmartParking/src/hooks/useAuth.ts:39-58`). Customer auth writes tokens to both localStorage and sessionStorage, then also creates a JS-readable cookie (`SmartParking/src/hooks/useCustomerAuth.ts:122-134`).

Impact:

- Any XSS can steal long-lived tokens.
- The JavaScript-created customer cookie is not `HttpOnly`, while the backend also sets an HttpOnly cookie. This creates a mixed model and weaker effective protection.

Recommendation:

- Prefer HttpOnly, Secure, SameSite cookies set by the backend.
- Avoid storing bearer tokens in localStorage.
- Add CSRF protection for cookie-authenticated unsafe methods.

### Medium: Global CORS Wildcards Are Used on Authenticated APIs

Many controllers set `Access-Control-Allow-Origin: *`, including login and payment controllers. Examples:

- `LoginAPIController.java` sets wildcard CORS in the POST handler.
- `PaymentController.java:79-82` allows all origins and the `Authorization` header.
- `MonthlyPassAPIController.java` does the same in `doOptions`.

Impact:

- Cross-origin behavior is overly permissive.
- If bearer tokens ever leak into another origin, the backend will accept browser requests from that origin.

Recommendation:

- Allow only the known frontend origins in development and deployment.
- Add `Vary: Origin`.
- Do not combine wildcard CORS with credentialed auth assumptions.

### Medium: Active Monthly Pass Uniqueness Is Not Enforced in the Database

The schema defines monthly passes at `database/db/MainParkingDB.sql:548-565`, then creates a plain index on `license_plate` at line 574. There is no filtered unique index preventing multiple active passes for one plate.

The controller checks for existing active passes before create, but the database should enforce this invariant too.

Recommendation:

- Add a filtered unique index such as one active/suspended/pending pass per normalized license plate, matching business rules.
- Normalize plate storage consistently before indexing.

### Medium: Staff Email and Phone Are Not Unique

The Staff table has a unique constraint on `name` only (`database/db/MainParkingDB.sql:201-215`). Login accepts phone, email, or name, but email and phone are not unique at schema level.

Impact:

- Duplicate staff emails/phones can cause ambiguous login, reset, and audit behavior.
- `recordFailedLoginAttempt` only increments when exactly one account matches, so duplicates can weaken lockout tracking.

Recommendation:

- Add unique constraints or filtered unique indexes for normalized staff email and phone.
- Use a stable login identifier, preferably email.

### Medium: Customer Optional Fields Conflict With Unique Constraints

`Customer.phone` is `NOT NULL` and unique; `identity_card` is nullable but unique (`database/db/MainParkingDB.sql:163-178`). Customer registration stores an empty string when phone or identity card is omitted.

Impact:

- Multiple customers without a phone or identity card can collide on `''`.
- Google-created customers currently use empty phone values, so more than one such account can fail on the unique phone constraint.

Recommendation:

- Store optional values as `NULL`, not empty strings.
- Use filtered unique indexes where the value is not null/blank.

### Medium: Manual JSON Parsing and Serialization Is Widespread

Several controllers parse JSON using regex or string search and build responses by string concatenation. Examples:

- `MonthlyPassAPIController.extractParam` at lines 652-655 and below.
- `LoginAPIController.extractJsonValue`.
- `CustomerAuthAPIController.extractJsonValue`.

Impact:

- Escaped quotes, nested values, arrays, and Unicode edge cases can parse incorrectly.
- Hand-built JSON increases accidental escaping bugs over time.

Recommendation:

- Use a JSON library consistently, such as Jackson or JSON-P.
- Centralize response DTO serialization.

### Medium: Mojibake Indicates Encoding Damage in Source Comments

Many files contain corrupted characters like `â”€â”€`, including `SmartParking/src/App.tsx`, backend controllers, and utility classes. This is mostly comments, but it signals inconsistent file encoding and makes code harder to maintain.

Recommendation:

- Standardize the repository on UTF-8.
- Replace decorative separator comments with ASCII or simple comments.
- Add editorconfig or IDE encoding settings.

### Low: Frontend Lint Warnings Point to Stale Closure Risks

Oxlint reported warnings in:

- `TrackPage.tsx:123-130` missing `query` dependency.
- `FeedbackPage.tsx:87-93` missing form field dependencies.
- `VehicleTrackingPage.tsx:108-114` polling effect missing `fetchVehicles` dependency.
- `BookPage.tsx:314-320`, `BookPage.tsx:576-590`, `BookPage.tsx:997-1003`, and `BookPage.tsx:1387-1399`.
- `AdminFacilityManagementPage.tsx:566` no-unused-expression style warning.

TypeScript passed, so these are not current compile blockers. The main risk is stale state in autofill, polling, slot rendering, captcha loading, or cleanup behavior.

Recommendation:

- Fix hook dependency warnings where the dependency should affect behavior.
- Convert functions used in effects to `useCallback` when needed.
- Replace short-circuit expression statements with clear `if` blocks.

### Low: Build and Dependency Hygiene Needs Cleanup

The repo contains committed `.class` files under `src/java`, duplicate JARs under `lib`, `web/WEB-INF`, and `web/WEB-INF/lib`, and legacy `dao_old`/`dto_old` packages are still referenced by current code (`TicketJpaController`, `AuthUtils`, `GmailNotifier`, and tests).

Impact:

- Builds are harder to reproduce.
- Old code paths can keep obsolete assumptions alive.
- Binary dependency drift is likely.

Recommendation:

- Remove compiled classes from source control.
- Choose one dependency location and document it.
- Migrate remaining `dao_old`/`dto_old` references or isolate legacy adapters clearly.

## Recommended Fix Order

1. Disable JPA schema auto-create and externalize all secrets.
2. Replace broad auth-filter public path rules with exact public allowlists.
3. Lock down ticket QR, mock payment, and monthly-pass mutation endpoints.
4. Make backend role checks authoritative and align frontend routes with them.
5. Replace in-memory sessions with durable session storage.
6. Add database uniqueness constraints for monthly passes, staff email/phone, and optional customer fields.
7. Move frontend auth to HttpOnly cookie-first behavior and remove token localStorage where practical.
8. Standardize JSON parsing/serialization.
9. Fix lint warnings and encoding damage.
10. Clean committed binaries and legacy dependency paths.

## Tooling Notes

`npm` and `npx` PowerShell wrapper scripts were blocked by execution policy, so checks were run through `npm.cmd` and `npx.cmd`.

No backend compilation was performed because the Ant/NetBeans build may write into `build/` or `dist/`, and the instruction was not to edit the project yet.
