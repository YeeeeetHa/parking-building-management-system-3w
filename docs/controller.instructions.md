---
description: Conventions for creating and modifying servlet controllers in the Parking Building Management System.
applyTo: '**/controller/*.java'
---

# Controller Conventions

Follow these rules whenever you create or modify a Java servlet controller in the `controller` package.

---

## 1. Overall Controller Structure

Every controller follows this skeleton:

```java
package controller;

// Java standard library
import java.io.IOException;
import java.io.PrintWriter;
// ... other JDK imports ...

// Jakarta / Servlet API
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

// Project DAO / DTO
import dao.XxxJpaController;
import dto.Xxx;

// Project utilities
import utils.JpaFactory;
import utils.AuthUtils;

/**
 * Brief one-line summary of what this controller does.
 *
 * <p>Optional longer description listing key endpoints, workflow, or
 * business rules this controller is responsible for.</p>
 *
 * @author Your Name
 */
@WebServlet(name = "XxxController", urlPatterns = { "/api/v1/xxx" })
public class XxxController extends HttpServlet {

    // DAO / Service fields
    private final XxxJpaController xxxDao = JpaFactory.getXxxController();

    // Constants
    private static final int SOME_LIMIT = 10;

    // HTTP method handlers
    @Override
    protected void doGet(...) { ... }

    @Override
    protected void doPost(...) { ... }

    // Private helper methods
    private void handleXxx(...) { ... }
}
```

### Key structural rules

- **Package**: Always `controller`.
- **Imports**: Group imports with blank-line separators in this order:
  1. Java standard library (`java.*`, `javax.*`)
  2. Servlet API (`javax.servlet.*`)
  3. Project DAO / DTO (`dao.*`, `dto.*`)
  4. Project utilities (`utils.*`)
- **Class-level Javadoc**: Every controller MUST have a class-level `/** ... */` or `/* ... */` comment that describes its purpose and lists the URL patterns it handles (see Section 3).
- **`@WebServlet`**: Always includes both `name` and `urlPatterns`. Use `urlPatterns = { "/api/v1/..." }` format.
- **DAO fields**: Declared `private final` at the top of the class body.
- **Constants**: Declared `private static final` before method definitions.

---

## 2. Obtaining JPA Controllers via `JpaFactory`

**Do NOT instantiate JPA controllers with `new` or with `EntityManagerFactory` directly.**  
Always obtain them through the singleton factory:

```java
import utils.JpaFactory;
import dao.BookingJpaController;
// ... other imports ...

private final BookingJpaController bookingDao = JpaFactory.getBookingController();
private final CustomerJpaController customerDao = JpaFactory.getCustomerController();
```

Before using a DAO, **read** `src/java/utils/JpaFactory.java` to see all available `getXxxController()` methods. The factory provides:

| Accessor | Returns |
|---|---|
| `JpaFactory.getAuditlogController()` | `AuditlogJpaController` |
| `JpaFactory.getBookingController()` | `BookingJpaController` |
| `JpaFactory.getCustomerController()` | `CustomerJpaController` |
| `JpaFactory.getFeedbackController()` | `FeedbackJpaController` |
| `JpaFactory.getParkingareaController()` | `ParkingareaJpaController` |
| `JpaFactory.getParkinglogController()` | `ParkinglogJpaController` |
| `JpaFactory.getParkingslotController()` | `ParkingslotJpaController` |
| `JpaFactory.getPaymentController()` | `PaymentJpaController` |
| `JpaFactory.getPaymentmethodController()` | `PaymentmethodJpaController` |
| `JpaFactory.getPricingrulesController()` | `PricingrulesJpaController` |
| `JpaFactory.getRefundexceptionController()` | `RefundexceptionJpaController` |
| `JpaFactory.getRevenueadjustmentController()` | `RevenueadjustmentJpaController` |
| `JpaFactory.getSlotholdController()` | `SlotholdJpaController` |
| `JpaFactory.getStaffController()` | `StaffJpaController` |
| `JpaFactory.getSystemConfigController()` | `SystemConfigJpaController` |
| `JpaFactory.getTicketController()` | `TicketJpaController` |
| `JpaFactory.getVehicleController()` | `VehicleJpaController` |
| `JpaFactory.getVehicletypeController()` | `VehicletypeJpaController` |

If the controller you need does not exist yet, create it in the `dao` package following the existing JPA controller pattern, then add a corresponding accessor to `JpaFactory`.

---

## 3. Commenting Requirements

### 3.1 Class-level comment

Every controller class MUST have a descriptive comment before the class declaration. Use one of these two styles:

**Style A — Javadoc block** (preferred for new code):
```java
/**
 * Handles password reset via email OTP.
 *
 * <p>Endpoints:
 * <ul>
 *   <li>POST /api/v1/auth/forgot-password — sends OTP to user's email</li>
 * </ul></p>
 *
 * @author Your Name
 */
```

**Style B — Multi-line block comment** (also acceptable):
```java
/*
 * PaymentController
 * Handles the two-step VNPay payment process for customer bookings.
 *
 * /api/v1/payment/create — Receives booking details and redirects to VNPay.
 * /api/v1/payment/return — VNPay callback; verifies hash and redirects.
 */
```

### 3.2 Method comments

**Every method** (including `private` helpers and `@Override` HTTP handlers) MUST have a Javadoc comment with:

- A short description of what the method does.
- `@param` for each parameter.
- `@return` if the method returns a value.
- `@throws` for each checked exception (at minimum `ServletException` and `IOException` for HTTP handlers).

Example:
```java
/**
 * Generates a random 6-digit numeric string for use as an OTP.
 *
 * @return a 6-digit random string
 */
private String generateOtp() { ... }
```

Example for an HTTP handler:
```java
/**
 * Handles POST requests for forgot password functionality.
 * Verifies the provided email address, generates a 6-digit OTP, and sends it to the user.
 *
 * @param request  the HTTP request containing the user's email address
 * @param response the HTTP response used to write the JSON result
 * @throws ServletException if a servlet-specific error occurs
 * @throws IOException      if an I/O error occurs
 */
@Override
protected void doPost(HttpServletRequest request, HttpServletResponse response)
        throws ServletException, IOException { ... }
```

### 3.3 Inline comments

Use `// section dividers` style comments to visually separate logical groups of methods within the class (e.g., HTTP handlers, private helpers, inner classes). Look at existing controllers like `StaffManagementController` and `PaymentController` for examples.

---

## 4. Adding a New Utility Class → Always Use `ParkingConstants`

If your controller requires a new utility class in the `utils` package (e.g., a new service, verifier, or helper), follow this rule:

> **NEVER hardcode configuration values in the new utility class.**  
> Instead, define the value as a `public static final` constant in `src/java/utils/ParkingConstants.java`,  
> and have the new utility class read the value from there.

### Step-by-step

1. **Add the constant** to `ParkingConstants.java` in the appropriate section (or create a new section if none fits):

```java
// ============================================================
//  YourNewUtil.java
// ============================================================
/** Description of the constant. */
public static final String YOUR_NEW_KEY = "your-value";
```

2. **Reference it** from your new utility class:

```java
package utils;

public class YourNewUtil {
    private static final String KEY = ParkingConstants.YOUR_NEW_KEY;

    public void doSomething() {
        // use KEY, not a hardcoded literal
    }
}
```

3. **Never** write `"some-value"` directly in a utility class when that value could reasonably be considered configuration. Sensitive values (API keys, secrets, URLs, magic numbers) MUST go through `ParkingConstants`.

### Existing sections in `ParkingConstants.java`

| Section | Source file | Examples |
|---|---|---|
| `AuthUtils.java` | Cookie name, JSON error bodies | `AUTH_COOKIE`, `UNAUTHORIZED_JSON` |
| `DbUtils.java` | Database connection params | `DB_SERVER`, `DB_URL`, `DB_PASSWORD` |
| `GeminiChatAssistant.java` & `GeminiSlotAdvisor.java` | Gemini model, API key var | `GEMINI_MODEL`, `GEMINI_API_KEY_VAR` |
| `GoogleIdTokenVerifier.java` | Google OAuth endpoints, client ID | `GOOGLE_CERTS_URL`, `GOOGLE_CLIENT_ID_VAR` |
| `InputValidator.java` | Regex patterns | `MOTORBIKE_PLATE_PATTERN`, `VIETNAMESE_NAME_PATTERN` |
| `PasswordUtils.java` | PBKDF2 parameters | `PBKDF2_PREFIX`, `PBKDF2_ITERATIONS` |
| `QrCodePng.java` | QR code dimensions | `QR_VERSION`, `QR_SIZE` |
| `QRUtils.java` | QR text prefix | `QR_TICKET_PREFIX` |
| `VNPayService.java` | VNPay sandbox config | `VNP_TMN_CODE`, `VNP_HASH_SECRET`, `VNP_URL` |

---

## 5. Path-Based Request Routing

For controllers that handle multiple sub-paths, use the `request.getPathInfo()` pattern:

```java
@Override
protected void doPost(HttpServletRequest request, HttpServletResponse response)
        throws ServletException, IOException {
    String pathInfo = request.getPathInfo();

    if ("/create".equals(pathInfo)) {
        handleCreate(request, response);
    } else if ("/update".equals(pathInfo)) {
        handleUpdate(request, response);
    } else {
        response.setStatus(HttpServletResponse.SC_NOT_FOUND);
    }
}
```

The corresponding `@WebServlet` should use a wildcard pattern:
```java
@WebServlet(name = "XxxController", urlPatterns = { "/api/v1/xxx/*" })
```

---

## 6. CORS and Content Type

Every JSON-returning handler method MUST set:
```java
response.setContentType("application/json;charset=UTF-8");
response.setHeader("Access-Control-Allow-Origin", "*");
```

For controllers that accept CORS preflight, include a `doOptions` override:
```java
@Override
protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
    response.setHeader("Access-Control-Allow-Origin", "*");
    response.setHeader("Access-Control-Allow-Methods", "GET, POST, PUT, OPTIONS");
    response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");
    response.setStatus(HttpServletResponse.SC_OK);
}
```

---

## 7. Error Handling Pattern

Use try-catch in every handler method. Return appropriate HTTP status codes:

```java
try {
    // ... business logic ...
    response.setStatus(HttpServletResponse.SC_OK);
    out.print("{\"success\":true,\"data\":" + jsonData + "}");
} catch (SomeSpecificException e) {
    response.setStatus(HttpServletResponse.SC_CONFLICT);  // 409
    out.print("{\"success\":false,\"message\":\"Specific error message.\"}");
} catch (Exception e) {
    response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);  // 500
    out.print("{\"success\":false,\"message\":\"Server error.\"}");
}
```

Common status codes:
- `SC_OK` (200) — success
- `SC_BAD_REQUEST` (400) — invalid input
- `SC_UNAUTHORIZED` (401) / `SC_FORBIDDEN` (403) — use `AuthUtils` helpers
- `SC_NOT_FOUND` (404) — resource not found
- `SC_CONFLICT` (409) — business rule conflict (e.g., slot already taken)
- `SC_SERVICE_UNAVAILABLE` (503) — external service failure
- `SC_INTERNAL_SERVER_ERROR` (500) — unexpected errors

---

## 8. DAO and DTO — Always Use the JPA Layer

Controllers **MUST NOT** access the database directly. All data access goes through the JPA layer:

| Layer | Package | Examples | Purpose |
|---|---|---|---|
| **DAO** | `dao` | `ParkingslotJpaController`, `BookingJpaController` | All database operations (CRUD + custom queries) |
| **DTO** | `dto` | `Parkingslot`, `Booking`, `Customer` | JPA entity classes that map to database tables |

### 8.1 Rules for rewriting or creating a controller

1. **Never call `getEntityManager()` in a controller.** The `EntityManager` is an internal DAO concern. Controllers only call public methods on `*JpaController` instances.

2. **Always obtain DAOs through `JpaFactory`** (see Section 2). Example:

   ```java
   // ✅ CORRECT — uses JPA DAO
   private final ParkingslotJpaController slotDao = JpaFactory.getParkingslotController();
   int[] totals = slotDao.getSlotSummaryTotals();

   // ❌ WRONG — direct EntityManager in controller
   List<Object[]> rows = slotDao.getEntityManager()
       .createQuery("SELECT ...", Object[].class)
       .getResultList();
   ```

3. **Use `dto.*` entity classes** when passing domain objects between controller and DAO. Do not invent parallel POJOs or raw `Map`/`List` structures when a JPA entity already represents the data.

4. **If a required DAO method does not exist**, add it to the appropriate `*JpaController` in the `dao` package — do NOT work around it in the controller. See Section 9 for the query policy.

---

## 9. SQL / JPQL Query Policy — Forbidden in Controllers

> **⚠️ Embedding JPQL or SQL query strings directly in a controller is FORBIDDEN.**
>
> Queries live in `utils.SQLCommands.java` as constants. The execution logic lives as a public method in the corresponding `dao.*JpaController`.

### 9.1 Step-by-step when a new query is needed

1. **Add the query string** to `src/java/utils/SQLCommands.java` as a `public static final String` constant. Every constant **MUST** include a Javadoc comment with:
   - Which controller uses it (e.g., `SlotSummaryController`)
   - Which DAO method wraps it (e.g., `ParkingslotJpaController.getSlotSummaryTotals()`)
   - What columns/values the query returns

   ```java
   // =========================================================================
   // SlotSummaryController  (GET /api/v1/slots/summary)
   // =========================================================================

   /**
    * <b>Controller:</b> {@code SlotSummaryController}
    * <br><b>DAO method:</b> {@code ParkingslotJpaController.getSlotSummaryTotals()}
    *
    * <p>Returns a single row: [totalSlots, occupiedSlots, reservedSlots].</p>
    */
   public static final String SLOT_SUMMARY_TOTALS =
       "SELECT COUNT(s), "
       + "COALESCE(SUM(CASE WHEN s.status = 'Occupied' THEN 1 ELSE 0 END), 0), "
       + "COALESCE(SUM(CASE WHEN s.status = 'Reserved' THEN 1 ELSE 0 END), 0) "
       + "FROM Parkingslot s";
   ```

2. **Add a public DAO method** to the corresponding `dao/*JpaController` that executes the query. The method:
   - References the constant from `SQLCommands` (never duplicates the query string)
   - Manages its own `EntityManager` lifecycle (open → execute → close in a `try-finally`)
   - Returns a typed result (primitive, array, `List`, or entity) — not a raw `EntityManager`

   ```java
   /**
    * Returns overall parking-slot totals as {@code [total, occupied, reserved]}.
    * Uses {@link utils.SQLCommands#SLOT_SUMMARY_TOTALS}.
    */
   public int[] getSlotSummaryTotals() {
       EntityManager em = getEntityManager();
       try {
           List<Object[]> rows = em.createQuery(
                   utils.SQLCommands.SLOT_SUMMARY_TOTALS, Object[].class)
               .getResultList();
           if (rows.isEmpty()) return new int[] {0, 0, 0};
           Object[] row = rows.get(0);
           return new int[] {
               ((Number) row[0]).intValue(),
               ((Number) row[1]).intValue(),
               ((Number) row[2]).intValue()
           };
       } finally {
           em.close();
       }
   }
   ```

3. **Call the DAO method from the controller** — clean, one-line calls:

   ```java
   // ✅ CORRECT
   int[] totals = slotDao.getSlotSummaryTotals();
   List<Object[]> zoneRows = slotDao.getSlotZoneBreakdown();
   ```

### 9.2 Summary of what is FORBIDDEN in controllers

| Forbidden pattern | Why | Where it belongs instead |
|---|---|---|
| `getEntityManager().createQuery(...)` | Leaks EntityManager outside DAO | DAO method in `*JpaController` |
| Inline JPQL/SQL strings (`"SELECT ..."`) | Scatters queries, no reuse | `utils.SQLCommands.java` constant |
| `getEntityManager()` called anywhere in a controller | Violates separation of concerns | Only inside `dao/*JpaController` methods |

---

## 10. Quick Checklist for a New Controller

Before submitting a new controller, verify:

- [ ] Package is `controller`
- [ ] Imports are grouped (stdlib → servlet → dao/dto → utils)
- [ ] Class-level Javadoc/block comment describes the controller's purpose and endpoints
- [ ] `@WebServlet` has both `name` and `urlPatterns`
- [ ] DAO fields obtained via `JpaFactory.getXxxController()`, NOT `new XxxDao()`
- [ ] `JpaFactory.java` was read to confirm the DAO exists; if not, it was created first
- [ ] **No `getEntityManager()` calls anywhere in the controller** — all data access goes through DAO methods
- [ ] **No inline JPQL/SQL strings** — every query is a constant in `utils.SQLCommands.java`
- [ ] **New queries follow the 3-step policy**: (1) constant in `SQLCommands.java` with doc, (2) method in `*JpaController`, (3) call from controller
- [ ] Every method has a full Javadoc (`@param`, `@throws`, `@return` where applicable)
- [ ] No hardcoded config values — any new constants were added to `ParkingConstants.java` first
- [ ] JSON responses set `Content-Type` and `Access-Control-Allow-Origin`
- [ ] Error handling uses try-catch with appropriate HTTP status codes
- [ ] Section divider comments (`// ...`) separate logical method groups
