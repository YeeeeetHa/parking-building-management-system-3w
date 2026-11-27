# SmartParking Feature Plan — Unified Account Architecture (No Guest Mode), Parking Plot Setup & Interactive Map

> [!NOTE]
> **Document Scope & Purpose**
> This plan defines the end-to-end consolidation of all user identities into a single `account` table (`account_type IN ('CUSTOMER', 'PARKING_OWNER', 'ADMIN')`), the complete removal of Guest Mode and legacy internal roles (`MANAGER`, `STAFF`, `ATTENDANT`), mandatory parking owner account setup, parking plot registration/management, dedicated image storage (`storage/profile_image` & `storage/parking_image`), PostgreSQL + Flyway schema migration, unified Spring Boot authentication & REST API contracts, and the React + Leaflet interactive map experience with customer-gated **"Go to location"** Google Maps navigation for SmartParking ([backend/](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/backend/) and [frontend/](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/frontend/)).

---

## 1. Feature Overview & Business Goals

SmartParking currently splits identities across separate `customer` (`REGISTERED` / `GUEST`) and `staff` (`ADMIN`, `MANAGER`, `STAFF`, `ATTENDANT`) tables in [MainParkingDB.sql](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/database/db/MainParkingDB.sql), alongside a dual-cookie security model and unauthenticated guest feedback/browsing. To establish a clean single-identity architecture and launch the **Parking Setup & Map Discovery** service, this plan introduces four connected pillars:

1. **Single `account` Table & Role Consolidation (`CUSTOMER`, `PARKING_OWNER`, `ADMIN`)**:
   - Consolidate the legacy `customer` and `staff` tables into one unified **`account`** table classified by `account_type IN ('CUSTOMER', 'PARKING_OWNER', 'ADMIN')`.
   - Remove legacy `MANAGER`, `STAFF`, and `ATTENDANT` roles as well as all `GUEST` records across the database, Spring Security RBAC rules, and React UI.
   - **`ADMIN`**: Manages the **entire platform** — System Overview analytics, Unified Account Management across all account types, Customer Feedback, Blacklist & Reports, Parking Plot Moderation, System Config, and Audit Logs.
   - **`PARKING_OWNER`**: Signs up with `account_type = 'PARKING_OWNER'`, completes mandatory account information before parking setup, and manages **only their own parking plot service** (plots, allowed vehicle types, fees, operating hours, amenities, photos, and customer instructions).
   - **`CUSTOMER`**: Must create an account (`account_type = 'CUSTOMER'`) and sign in to use SmartParking customer services — clicking **"Go to location"** on a parking plot (redirecting to Google Maps directions), managing their profile (`/customer/dashboard`), and submitting/tracking feedback (`/customer/feedback`).
2. **Complete Removal of Guest Mode (While Keeping `/map` Viewable)**:
   - Unauthenticated visitors can view the landing page (`/`), legal pages (`/privacy-policy`, `/terms-of-service`), authentication pages (`/login`, `/register`, `/forgot-password`, `/reset-password`), **and browse the read-only interactive parking map (`/map`)** to inspect published parking locations, allowed vehicle types, fees, and owner notes.
   - However, Guest Mode accounts, guest feedback submissions, and the navbar Guest badge/popover are removed completely. Customers **must create an account and sign in** before using interactive services such as clicking **"Go to location"** (Google Maps redirect), Customer Dashboard (`/customer/dashboard`), Profile management, or Customer Feedback (`/customer/feedback`). Attempting those actions while unauthenticated redirects to `/login?next=...` (UI) or returns `401 Unauthorized` (API).
3. **Owner Sign-Up & Mandatory Account Setup Gate**:
   - Parking owners self-register via `/register` (choosing **Parking Owner**) or `/owner/register` (email + password + 6-digit email OTP), creating a row in `account` with `account_type = 'PARKING_OWNER'` and `profile_completed = FALSE`.
   - Before setting up or publishing any parking plot, the owner **must** complete their required account information (`name`, `phone`, `business_name`, `identity_card`, `address`, plus optional `support_email`, `description`). Enforced strictly at the **database** (`CK_account_owner_profile_gate` + trigger on `parking_plot`), **backend API** (`403 OWNER_PROFILE_INCOMPLETE`), and **frontend route guard** (`OwnerProfileGuard`) layers.
4. **Parking Plot Setup, Image Storage & Live Interactive Map**:
   - Once their account profile is complete, a `PARKING_OWNER` can create, edit, publish, pause, or archive one or more parking plots with:
     - Plot name, street address, ward/district, city, and exact coordinates (`latitude`, `longitude`) via address geocoding or interactive map pin placement.
     - **Allowed vehicle types** (Motorbike, Bicycle, 4-Seat Car, 7-Seat Car, Electric Bike, EV Car, Van/Truck) with optional per-type capacity.
     - **Flexible fee schedule per allowed vehicle type** (hourly base + extra hour + daily cap, flat per-entry, daily, overnight, monthly pass, or free, plus per-type fee notes).
     - **Operating hours** (24/7 or custom schedule), contact phone, structured **amenities** (covered roof, CCTV, 24/7 security, EV charging, cashless payment, etc.), optional photos stored in [storage/parking_image](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/storage/parking_image), and **additional information for customers** (entrance landmarks, height clearance limits, rules, special instructions).
   - User profile pictures across account types are stored in [storage/profile_image](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/storage/profile_image).
   - When a parking plot is registered (`PUBLISHED`), it immediately appears on the interactive map (`/map`) where visitors and signed-in users can browse, search, filter by vehicle type or max fee, and inspect plot info, fees, and owner notes, and signed-in users can click **"Go to location"** to open Google Maps directions.

---

## 2. Key Architectural Decisions

| Area | Decision | Rationale & Codebase Alignment |
| --- | --- | --- |
| **Single `account` Table (`account_type`)** | **Consolidate `customer` and `staff` into one `account` table (`account_id INTEGER PK`, `account_type IN ('CUSTOMER', 'PARKING_OWNER', 'ADMIN')`)** with owner setup columns directly on `account` | Eliminates duplicate auth/lockout columns, removes `staff.staff_id SMALLINT` (32,767-row limit), collapses `system_notification` dual FKs (`customer_id`/`staff_id`) into one `account_id`, and removes the need for a separate owner extension table. With `UNIQUE (email)`, each email maps strictly to one `account_type`; the 4 overlapping emails in [MainParkingDB_SeedData.sql](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/database/db/MainParkingDB_SeedData.sql) must be deduplicated during migration/seeding. |
| **No Guest Mode + Public Read-Only Map** | **Unauthenticated visitors may view `/map` (read-only via `GET /api/v1/public/parking-plots/**` & `GET /api/v1/public/vehicle-types`), while customers must create/sign in to an `account` (`email NOT NULL`, `password_hash NOT NULL`) to use services** | Removes legacy `GUEST` customer rows, `support_case.guest_*` columns, `POST /api/v1/public/feedback`, and the navbar Guest badge/popover, while letting prospective users discover plots on `/map` and requiring a signed-in account for **"Go to location"** (Google Maps redirect), `/customer/dashboard`, `/customer/feedback`, and geocoding/owner/admin APIs. |
| **Unified Single-Realm Auth & 2-Chain Security** | **Collapse 3-chain dual-cookie security into 2 chains in [SecurityConfig.java](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/backend/src/main/java/com/parking_service/parking_service/common/config/SecurityConfig.java)** with a single `SP_AUTH` cookie + `AccountTokenAuthenticationFilter` + `AccountPrincipal` | `@Order(1)` permits `/api/v1/auth/**`, `/api/v1/public/parking-plots/**`, `/api/v1/public/vehicle-types`, `/api/v1/public/config`, `/api/v1/public/health`, `/uploads/**`, `/storage/profile_image/**`, and `/storage/parking_image/**`. `@Order(2)` remains fail-closed (`SP_AUTH`) for `/api/v1/geocode*`, `/api/v1/customer/**`, `/api/v1/owner/**`, `/api/v1/admin/**`, `/api/v1/me/**`, and all other `/api/v1/**`, enforcing `ROLE_CUSTOMER`, `ROLE_PARKING_OWNER`, and `ROLE_ADMIN` via `@PreAuthorize`. |
| **Local Image Storage** | **Dedicated directories: [storage/profile_image](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/storage/profile_image) for profile avatars & [storage/parking_image](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/storage/parking_image) for parking plot photos**, governed by dynamic `system_config` policies | Configured via `SMARTPARKING_PROFILE_IMAGE_DIR` (default `../storage/profile_image`) and `SMARTPARKING_PARKING_IMAGE_DIR` (default `../storage/parking_image`) in [AppProperties.java](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/backend/src/main/java/com/parking_service/parking_service/common/config/AppProperties.java) and exposed via Spring MVC resource handlers `/storage/profile_image/**` and `/storage/parking_image/**` in [WebMvcConfig.java](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/backend/src/main/java/com/parking_service/parking_service/common/config/WebMvcConfig.java). Max image size (`PARKING_IMAGE_MAX_SIZE_MB`, `PROFILE_IMAGE_MAX_SIZE_MB`), allowed extensions (`PARKING_IMAGE_ALLOWED_TYPES`, `PROFILE_IMAGE_ALLOWED_TYPES`, e.g., `.png, .jpg, .jpeg, .webp`), and maximum parking plot images (`PARKING_IMAGE_MAX_COUNT`) are dynamically managed in `system_config` (Admin System Config UI) rather than hardcoded. |
| **Mandatory Owner Profile Gate** | **DB `CK_account_owner_profile_gate` + `trg_parking_plot_owner_check` + Backend `403 OWNER_PROFILE_INCOMPLETE` + Frontend `OwnerProfileGuard`** | Enforces *"the owner has to set up their account with their information before setting up the parking service"* at database, API, and UI tiers so it cannot be bypassed by direct API calls or manual URL navigation. |
| **Vehicle Types & Fees Modeling** | **Normalized `vehicle_type` lookup + `parking_plot_vehicle_fee` (`UNIQUE (plot_id, vehicle_type_id)`)** | Strict 3NF compliance aligned with [MainParkingDB_Redesign_Plan.md](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/database/db/MainParkingDB_Redesign_Plan.md): one normalized join table defines both accepted vehicle types and their fee schedules. |
| **Backend Fee Calculator Engine** | **Stateless backend domain engine (`ParkingFeeCalculatorEngine`) + `POST /api/v1/public/parking-plots/{plotId}/calculate-fee`** | Authoritative server-side fee engine that calculates exact customer parking session prices from `parking_plot_vehicle_fee` rules (`HOURLY`, `FLAT_PER_ENTRY`, `DAILY`, `FREE`, extra hour rates, daily caps, overnight surcharges, and monthly pass comparisons) with an itemized breakdown. |
| **Plot Publication Lifecycle** | **Instant `PUBLISHED` on registration + `DRAFT` / `PAUSED` / `SUSPENDED` / `ARCHIVED`** | Directly satisfies *"When a parking plot is registered, it will be shown on the map of the site."* Owners can save drafts or pause anytime; `ADMIN` can moderate (`SUSPEND` / `RESTORE` from `SUSPENDED` to `PUBLISHED`), with **both actions requiring a moderation note (max 1000 characters)** and audit logging. |
| **Interactive Map & Geocoding** | **Leaflet (`leaflet` + `@types/leaflet`) custom React wrapper + authenticated Backend Nominatim proxy (`/api/v1/geocode`, Redis 24h cache) + Google Maps "Go to location" redirect** | Zero API-key/billing dependency, full compatibility with **React 19 + Vite 8 + TypeScript 6**, theme-synced Light/Dark tiles via [ThemeContext.tsx](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/frontend/src/context/ThemeContext.tsx), price-pill markers, draggable pin precision, and customer-gated Google Maps directions redirect. |
| **Flyway & Package Structure** | **Flyway `V3__unified_account_no_guest_and_parking_setup.sql` + unified `account`, `auth`, `owner`, `parkingplot` packages** | Follows existing Spring Boot 4.2.0 / Java 25 package-by-feature architecture (`Lombok`, `MapStruct`, Java `record` DTOs, `JpaSpecificationExecutor`, `@FlexiblePayload`). |

---

## 3. Account Type Consolidation & Permission Matrix

### 3.1 Legacy Identity Consolidation Mapping

| Legacy Entity / Role | Target in Unified `account` Table | Notes |
| --- | --- | --- |
| `customer` (`account_type = 'REGISTERED'`) | **`account` (`account_type = 'CUSTOMER'`, `profile_completed = TRUE`)** | Preserves `name`, `email`, `password_hash`, `identity_card`, `address`, `status`, lockout counters; overlapping seed emails with `ADMIN` accounts are deduplicated. |
| `customer` (`account_type = 'GUEST'`) | **Removed** | Legacy `GUEST` records and guest-only feedback fields are dropped; customers must register and sign in. |
| `staff` (`role = 'ADMIN'`) | **`account` (`account_type = 'ADMIN'`, `profile_completed = TRUE`)** | Retains full platform administration capabilities. |
| `staff` (`role = 'MANAGER'`) | **Migrated to `account` (`account_type = 'ADMIN'`, `profile_completed = TRUE`)** | Eliminates `MANAGER` role while keeping historical FKs valid; `ADMIN` owns full system management. |
| `staff` (`role IN ('STAFF', 'ATTENDANT')`) | **Removed** (legacy seed rows migrated as `INACTIVE` in `V3` to preserve audit history; clean seed data has only `ADMIN`, `PARKING_OWNER`, `CUSTOMER`) | Removes `STAFF` and `ATTENDANT` roles completely from code, RBAC, and active workflows. |
| *(New)* | **`account` (`account_type = 'PARKING_OWNER'`, `profile_completed = FALSE`)** | Self-registers via `/register` or `/owner/register`, completes mandatory account setup, and manages only their own parking plots and fees. |

### 3.2 Target Permissions Matrix

| Capability / Area | Unauthenticated Visitor | `CUSTOMER` | `PARKING_OWNER` | `ADMIN` |
| --- | :---: | :---: | :---: | :---: |
| View landing page (`/`), legal pages, `/login`, `/register`, `/forgot-password` | Yes | Landing only *(auth routes redirect)* | Landing only *(auth routes redirect)* | Landing only *(auth routes redirect)* |
| Browse interactive parking map, search/filter plots, view fees & notes (`/map`) | **Yes** *(read-only)* | **Yes** | **Yes** | **Yes** |
| Click **"Go to location"** on a parking plot (Redirect to Google Maps) | **No** *(redirects to `/login?next=/map?plotId={id}`)* | **Yes** | **Yes** | **Yes** |
| Customer portal, profile management, submit & view feedback (`/customer/*`) | **No** *(redirects to `/login`)* | **Yes** | — | — |
| Complete/update mandatory Parking Owner account setup (`/owner/setup-account`) | — | — | **Yes** | — |
| Create, edit, publish, pause, archive **own** parking plots (`/owner/dashboard`, `/owner/plots/*`) | — | — | **Yes** *(if `profile_completed = true`)* | — |
| View & moderate **all** parking plots (`SUSPEND` / `RESTORE`) | — | — | — | **Yes** |
| System Overview & Analytics Dashboard (`/admin/dashboard`) | — | — | — | **Yes** |
| Unified Account Management — Customers, Parking Owners & Admins (`/admin/accounts`) | — | — | — | **Yes** |
| Customer Feedback Management (`/admin/customer-feedback`) | — | — | — | **Yes** |
| Blacklist & Reports Management (`/admin/blacklist` & `/staff/blacklist`) | — | — | — | **Yes** |
| System Config & Audit Logs (`/admin/system-config`, `/admin/audit-logs`) | — | — | — | **Yes** |

---

## 4. End-to-End User Flows & State Lifecycle

### 4.1 Customer & Parking Owner Onboarding to Interactive Map Flow

```mermaid
flowchart TD
    V["Visitor opens SmartParking"] -->|"Opens /map (Read-Only Browsing)"| MAP["Interactive Map at /map: Search, Filter & Inspect Plot Info / Fees / Notes"]
    MAP -->|"Clicks 'Go to location' without Session"| L["Redirected to /login?next=/map?plotId={id} or /register"]
    V -->|"Clicks Sign Up / Customer Portal"| L

    L -->|"Selects Customer Sign Up"| CR["Register at /register (Email + Password + 6-digit OTP)"]
    CR --> CA["Created in account (account_type = CUSTOMER, profile_completed = true)"]
    CA --> CS["Issued SP_AUTH Session"]
    CS -->|"Returns to /map or /customer/dashboard & /customer/feedback"| MAP
    MAP -->|"Signed-in Account clicks 'Go to location'"| GMAPS["Opens Google Maps Directions (https://www.google.com/maps/dir/?api=1&destination=lat,lng)"]

    L -->|"Selects Parking Owner Sign Up"| OR["Register at /register or /owner/register (Email + Password + OTP)"]
    OR --> OA["Created in account (account_type = PARKING_OWNER, profile_completed = false)"]
    OA --> OS["Issued SP_AUTH Session"]
    OS --> GATE{"Owner Profile Completed?"}
    GATE -->|"No (Blocked by Guard & API 403)"| SETUP["Mandatory Account Setup at /owner/setup-account"]
    SETUP -->|"Save Name, Phone, Business Name, ID Card, Address"| DONE["profile_completed = true on account"]
    GATE -->|"Yes"| DONE
    DONE --> OD["Owner Dashboard at /owner/dashboard"]
    OD --> WIZ["Add Parking Plot Wizard at /owner/plots/new"]
    WIZ --> S1["Step 1: Plot Name, Address & Map Pin (Lat/Lng)"]
    S1 --> S2["Step 2: Allowed Vehicle Types & Fee Schedule"]
    S2 --> S3["Step 3: Operating Hours, Amenities, Notes & Photos (storage/parking_image)"]
    S3 --> MODE{"Save Mode"}
    MODE -->|"Save Draft"| DR["status = DRAFT (Hidden from Map)"]
    MODE -->|"Register & Publish"| PUB["status = PUBLISHED (Live on Public Map)"]
    PUB --> MAP
```

### 4.2 Parking Plot Status Lifecycle & State Transition Conditions

```mermaid
stateDiagram-v2
    [*] --> DRAFT: Owner saves incomplete plot
    [*] --> PUBLISHED: Owner registers & publishes plot
    DRAFT --> PUBLISHED: Owner publishes plot
    PUBLISHED --> PAUSED: Owner temporarily hides plot
    PAUSED --> PUBLISHED: Owner resumes listing
    PUBLISHED --> SUSPENDED: Admin moderates plot
    PAUSED --> SUSPENDED: Admin moderates plot
    SUSPENDED --> PUBLISHED: Admin restores plot
    DRAFT --> ARCHIVED: Owner deletes plot
    PUBLISHED --> ARCHIVED: Owner deletes plot
    PAUSED --> ARCHIVED: Owner deletes plot
```

#### Allowed State Transitions & Preconditions

| From -> To | Allowed Actor | Required Conditions | Side Effects | Error if Violated |
| --- | --- | --- | --- | --- |
| `[*] -> DRAFT` | `PARKING_OWNER` | Caller `account.status = 'ACTIVE'` & `profile_completed = TRUE`; valid `name`, `addressLine`, `city`, `latitude`, `longitude` (`vehicleFees` optional in draft) | Creates row with `status = 'DRAFT'`, `published_at = NULL` | `403 OWNER_PROFILE_INCOMPLETE`, `400 VALIDATION_ERROR` |
| `[*] -> PUBLISHED` | `PARKING_OWNER` | Caller `ACTIVE` & `profile_completed = TRUE`; all required plot info & coordinates valid; **>= 1 active `vehicleFee`** with valid non-negative fees | Creates row with `status = 'PUBLISHED'`, `published_at = NOW()`; immediately visible on `/map` | `403 OWNER_PROFILE_INCOMPLETE`, `400 PLOT_MISSING_VEHICLE_FEES` |
| `DRAFT -> PUBLISHED` | `PARKING_OWNER` *(plot owner only)* | Caller owns plot, `ACTIVE`, `profile_completed = TRUE`; all required plot fields valid; **>= 1 active `vehicleFee`** exists | Sets `status = 'PUBLISHED'`, `published_at = COALESCE(published_at, NOW())`; visible on `/map` | `400 PLOT_MISSING_VEHICLE_FEES`, `403 OWNER_PROFILE_INCOMPLETE`, `403 FORBIDDEN` |
| `PUBLISHED -> PAUSED` | `PARKING_OWNER` *(plot owner only)* | Caller owns plot; current status is `PUBLISHED` | Sets `status = 'PAUSED'`; immediately hidden from `/map` | `403 FORBIDDEN`, `409 INVALID_STATE_TRANSITION` |
| `PAUSED -> PUBLISHED` | `PARKING_OWNER` *(plot owner only)* | Caller owns plot, `ACTIVE`, `profile_completed = TRUE`; **>= 1 active `vehicleFee`** exists | Sets `status = 'PUBLISHED'`; immediately reappears on `/map` | `400 PLOT_MISSING_VEHICLE_FEES`, `403 OWNER_PROFILE_INCOMPLETE` |
| `PUBLISHED \| PAUSED -> DRAFT` | `PARKING_OWNER` *(plot owner only)* | Caller owns plot; current status is `PUBLISHED` or `PAUSED` (never `SUSPENDED` or `ARCHIVED`) | Sets `status = 'DRAFT'`; hidden from `/map` | `403 PLOT_SUSPENDED_BY_ADMIN`, `409 INVALID_STATE_TRANSITION` |
| `PUBLISHED \| PAUSED -> SUSPENDED` | `ADMIN` only | Current status is `PUBLISHED` or `PAUSED`; non-empty `moderationNote` (5–1000 chars) | Sets `status = 'SUSPENDED'`, `moderation_note`, `moderated_by_account_id`, writes `audit_log`, sends `system_notification` to `owner_account_id`; hidden from `/map` | `400 MODERATION_NOTE_REQUIRED`, `400 VALIDATION_ERROR`, `409 INVALID_STATE_TRANSITION` |
| `SUSPENDED -> PUBLISHED` | `ADMIN` only | Current status is `SUSPENDED`; **mandatory non-empty `moderationNote` (1–1000 chars)**; owner account is `ACTIVE` with `profile_completed = TRUE`; plot has **>= 1 active `vehicleFee`** | Sets `status = 'PUBLISHED'`, updates `moderation_note` / `moderated_by_account_id`, writes `audit_log`, notifies owner | `400 MODERATION_NOTE_REQUIRED`, `400 VALIDATION_ERROR`, `400 PLOT_CANNOT_RESTORE`, `409 INVALID_STATE_TRANSITION` |
| `DRAFT \| PUBLISHED \| PAUSED -> ARCHIVED` *(Owner)* / `DRAFT \| PUBLISHED \| PAUSED \| SUSPENDED -> ARCHIVED` *(Admin)* | `PARKING_OWNER` *(own plot)* or `ADMIN` | Plot is not already `ARCHIVED`; if actor is `PARKING_OWNER`, current status cannot be `SUSPENDED` | Soft-deletes plot (`status = 'ARCHIVED'`, terminal state); immediately removed from `/map` and active owner list | `403 PLOT_SUSPENDED_BY_ADMIN`, `409 PLOT_ARCHIVED_TERMINAL` |

#### Explicitly Forbidden Transitions

| Attempted Transition | Actor | HTTP Status & Error Code | Reason |
| --- | --- | --- | --- |
| `SUSPENDED -> PUBLISHED \| PAUSED \| DRAFT \| ARCHIVED` | `PARKING_OWNER` | `403` `PLOT_SUSPENDED_BY_ADMIN` | Only an `ADMIN` may restore or dispose of a moderated/suspended listing. |
| `ARCHIVED -> *` *(any target state)* | Any | `409` `PLOT_ARCHIVED_TERMINAL` | `ARCHIVED` is a terminal soft-delete state; owners must register a new plot instead. |
| `DRAFT -> PAUSED` or `DRAFT -> SUSPENDED` | Any | `409` `INVALID_STATE_TRANSITION` | Draft listings are already unpublished and cannot be paused or suspended. |
| Same-state transition (e.g., `PUBLISHED -> PUBLISHED`) | Any | `409` `INVALID_STATE_TRANSITION` | Prevents redundant status updates, audit logs, and duplicate notifications. |
| Any transition on a plot owned by another account | `PARKING_OWNER` | `403` `FORBIDDEN` | Cross-owner IDOR protection (`plot.ownerAccountId == principal.accountId()`). |

> [!IMPORTANT]
> **Map Visibility Invariant**: Only plots where `parking_plot.status = 'PUBLISHED'`, `account.account_type = 'PARKING_OWNER'`, `account.status = 'ACTIVE'`, and `account.profile_completed = TRUE` are returned by `GET /api/v1/public/parking-plots/**`. Locking or deactivating a `PARKING_OWNER` account in Admin Account Management immediately hides all of their plots from `/map`.

---

## 5. Database Schema Design (PostgreSQL + Flyway)

Add Flyway migration **`backend/src/main/resources/db/migration/V3__unified_account_no_guest_and_parking_setup.sql`** (building on `V1__baseline_schema.sql` and `V2__allow_deleted_staff_status.sql`) and update [MainParkingDB.sql](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/database/db/MainParkingDB.sql) to reflect the **13-table** unified schema (`account`, `operational_exception`, `support_case`, `case_attachment`, `blacklist_entry`, `audit_log`, `system_config`, `system_notification`, `vehicle_type`, `parking_plot`, `parking_plot_vehicle_fee`, `parking_plot_amenity`, `parking_plot_photo`).

### 5.1 Entity-Relationship Diagram

```mermaid
erDiagram
    ACCOUNT ||--o{ PARKING_PLOT : "owns when account_type = PARKING_OWNER"
    ACCOUNT ||--o{ PARKING_PLOT : "moderates when account_type = ADMIN (nullable)"
    ACCOUNT ||--o{ SUPPORT_CASE : "submits as CUSTOMER"
    ACCOUNT ||--o{ SUPPORT_CASE : "handles as ADMIN (nullable)"
    ACCOUNT ||--o{ BLACKLIST_ENTRY : "subject / reported / reviewed"
    ACCOUNT ||--o{ OPERATIONAL_EXCEPTION : "created / handled as ADMIN"
    ACCOUNT ||--o{ AUDIT_LOG : "records action"
    ACCOUNT ||--o{ SYSTEM_NOTIFICATION : "receives via account_id"
    PARKING_PLOT ||--|{ PARKING_PLOT_VEHICLE_FEE : "defines allowed types & fees"
    VEHICLE_TYPE ||--o{ PARKING_PLOT_VEHICLE_FEE : "categorizes"
    PARKING_PLOT ||--o{ PARKING_PLOT_AMENITY : "offers"
    PARKING_PLOT ||--o{ PARKING_PLOT_PHOTO : "displays"

    ACCOUNT {
        int account_id PK
        varchar account_type "CUSTOMER | PARKING_OWNER | ADMIN"
        varchar name
        varchar email UK
        varchar phone
        varchar password_hash
        varchar identity_card UK
        varchar address
        varchar business_name
        varchar support_email
        varchar profile_picture
        varchar description
        boolean profile_completed
        timestamp profile_completed_at
        varchar status "ACTIVE | INACTIVE | LOCKED | SUSPENDED | DELETED"
        smallint failed_attempts
        timestamp locked_until
        timestamp created_at
        timestamp updated_at
    }

    VEHICLE_TYPE {
        smallint vehicle_type_id PK
        varchar code UK
        varchar display_name
        varchar icon_name
        smallint sort_order
        boolean is_active
    }

    PARKING_PLOT {
        int plot_id PK
        int owner_account_id FK
        varchar name
        varchar address_line
        varchar ward_district
        varchar city
        numeric latitude
        numeric longitude
        int total_capacity
        varchar operating_hours
        boolean is_open_24h
        varchar contact_phone
        varchar additional_info
        varchar status
        varchar moderation_note
        int moderated_by_account_id FK
        timestamp published_at
        timestamp created_at
        timestamp updated_at
    }

    PARKING_PLOT_VEHICLE_FEE {
        int plot_fee_id PK
        int plot_id FK
        smallint vehicle_type_id FK
        int capacity
        varchar pricing_model
        numeric base_fee
        numeric extra_hour_fee
        numeric daily_max_fee
        numeric overnight_fee
        numeric monthly_fee
        varchar currency
        varchar fee_note
        boolean is_active
    }

    PARKING_PLOT_AMENITY {
        int plot_id PK,FK
        varchar amenity_code PK
    }

    PARKING_PLOT_PHOTO {
        int photo_id PK
        int plot_id FK
        varchar file_name
        varchar file_path
        varchar file_type
        int file_size_bytes
        boolean is_cover
        smallint sort_order
        timestamp uploaded_at
    }
```

### 5.2 PostgreSQL DDL Specification (`V3__unified_account_no_guest_and_parking_setup.sql`)

```sql
-- =====================================================================
-- V3: Unified Account Table (CUSTOMER, PARKING_OWNER, ADMIN),
--     Removal of Guest Mode, and Parking Plot Setup Schema
-- =====================================================================

-- 1. Create the single unified account table
CREATE TABLE account (
    account_id           INTEGER GENERATED BY DEFAULT AS IDENTITY NOT NULL,
    account_type         VARCHAR(20)  NOT NULL,
    name                 VARCHAR(100) NOT NULL,
    email                VARCHAR(100) NOT NULL,
    phone                VARCHAR(20)  NULL,
    password_hash        VARCHAR(255) NOT NULL,
    identity_card        VARCHAR(30)  NULL,
    address              VARCHAR(255) NULL,
    business_name        VARCHAR(150) NULL,
    support_email        VARCHAR(100) NULL,
    profile_picture      VARCHAR(255) NULL,
    description          VARCHAR(500) NULL,
    profile_completed    BOOLEAN      NOT NULL DEFAULT FALSE,
    profile_completed_at TIMESTAMP(0) NULL,
    status               VARCHAR(15)  NOT NULL DEFAULT 'ACTIVE',
    failed_attempts      SMALLINT     NOT NULL DEFAULT 0,
    locked_until         TIMESTAMP(0) NULL,
    created_at           TIMESTAMP(0) NOT NULL DEFAULT LOCALTIMESTAMP(0),
    updated_at           TIMESTAMP(0) NOT NULL DEFAULT LOCALTIMESTAMP(0),
    CONSTRAINT PK_account                 PRIMARY KEY (account_id),
    CONSTRAINT UQ_account_email           UNIQUE (email),
    CONSTRAINT CK_account_type            CHECK (account_type IN ('CUSTOMER', 'PARKING_OWNER', 'ADMIN')),
    CONSTRAINT CK_account_email           CHECK (email = LOWER(BTRIM(email))),
    CONSTRAINT CK_account_support_email   CHECK (support_email IS NULL OR support_email = LOWER(BTRIM(support_email))),
    CONSTRAINT CK_account_status          CHECK (status IN ('ACTIVE', 'INACTIVE', 'LOCKED', 'SUSPENDED', 'DELETED')),
    CONSTRAINT CK_account_failed_attempts CHECK (failed_attempts >= 0),
    CONSTRAINT CK_account_owner_profile_gate CHECK (
        account_type <> 'PARKING_OWNER' OR profile_completed = FALSE OR (
            BTRIM(name) <> '' AND
            phone IS NOT NULL AND BTRIM(phone) <> '' AND
            business_name IS NOT NULL AND BTRIM(business_name) <> '' AND
            identity_card IS NOT NULL AND BTRIM(identity_card) <> '' AND
            address IS NOT NULL AND BTRIM(address) <> ''
        )
    )
);

CREATE UNIQUE INDEX UQ_account_identity_card
    ON account(identity_card)
    WHERE identity_card IS NOT NULL AND identity_card <> '';

CREATE INDEX IX_account_type_status
    ON account(account_type, status, created_at DESC);

-- 2. Safely migrate legacy staff and registered customer rows without ID/email collisions
CREATE TEMP TABLE _mig_staff_map (
    old_staff_id   SMALLINT NOT NULL PRIMARY KEY,
    new_account_id INTEGER  NOT NULL
);

CREATE TEMP TABLE _mig_customer_map (
    old_customer_id INTEGER NOT NULL PRIMARY KEY,
    new_account_id  INTEGER NOT NULL
);

-- 2a. Migrate staff -> account (ADMIN/MANAGER -> ADMIN; legacy STAFF/ATTENDANT -> INACTIVE PARKING_OWNER)
DO $$
DECLARE
    r RECORD;
    v_new_id INTEGER;
    v_type VARCHAR(20);
    v_status VARCHAR(15);
    v_completed BOOLEAN;
BEGIN
    FOR r IN SELECT * FROM staff ORDER BY staff_id LOOP
        IF UPPER(r.role) IN ('ADMIN', 'MANAGER') THEN
            v_type := 'ADMIN';
            v_status := r.status;
            v_completed := TRUE;
        ELSE
            v_type := 'PARKING_OWNER';
            v_status := 'INACTIVE';
            v_completed := FALSE;
        END IF;

        INSERT INTO account (
            account_type, name, email, phone, password_hash,
            profile_picture, description, profile_completed,
            profile_completed_at, status, failed_attempts, locked_until, created_at
        ) VALUES (
            v_type, r.name, LOWER(BTRIM(r.email)), r.phone, r.password_hash,
            r.profile_picture, r.description, v_completed,
            CASE WHEN v_completed THEN r.created_at ELSE NULL END,
            v_status, r.failed_attempts, r.locked_until, r.created_at
        )
        RETURNING account_id INTO v_new_id;

        INSERT INTO _mig_staff_map (old_staff_id, new_account_id)
        VALUES (r.staff_id, v_new_id);
    END LOOP;
END $$;

-- 2b. Migrate REGISTERED customers -> account (drop GUEST rows; remap any seed email collision with ADMIN)
DO $$
DECLARE
    r RECORD;
    v_new_id INTEGER;
    v_existing_id INTEGER;
    v_clean_email VARCHAR(100);
BEGIN
    FOR r IN
        SELECT * FROM customer
        WHERE account_type = 'REGISTERED'
          AND email IS NOT NULL
          AND password_hash IS NOT NULL
        ORDER BY customer_id
    LOOP
        v_clean_email := LOWER(BTRIM(r.email));
        SELECT account_id INTO v_existing_id FROM account WHERE email = v_clean_email;

        IF v_existing_id IS NOT NULL THEN
            -- Legacy seed files shared 4 emails across both staff and customer; keep distinct emails per account
            v_clean_email := 'customer+' || r.customer_id || '+' || v_clean_email;
        END IF;

        INSERT INTO account (
            account_type, name, email, password_hash, identity_card, address,
            profile_completed, profile_completed_at, status, failed_attempts, locked_until, created_at
        ) VALUES (
            'CUSTOMER', r.name, v_clean_email, r.password_hash, r.identity_card, r.address,
            TRUE, r.created_at, r.status, r.failed_attempts, r.locked_until, r.created_at
        )
        RETURNING account_id INTO v_new_id;

        INSERT INTO _mig_customer_map (old_customer_id, new_account_id)
        VALUES (r.customer_id, v_new_id);
    END LOOP;
END $$;

-- 3. Remap existing FKs to account(account_id) and remove guest columns

-- 3a. operational_exception
ALTER TABLE operational_exception
    ADD COLUMN created_by_account_id INTEGER NULL,
    ADD COLUMN handled_by_account_id INTEGER NULL;

UPDATE operational_exception oe
SET created_by_account_id = sm.new_account_id
FROM _mig_staff_map sm
WHERE oe.created_by_staff_id = sm.old_staff_id;

UPDATE operational_exception oe
SET handled_by_account_id = sm.new_account_id
FROM _mig_staff_map sm
WHERE oe.handled_by_staff_id = sm.old_staff_id;

ALTER TABLE operational_exception
    DROP CONSTRAINT IF EXISTS FK_oe_created_staff,
    DROP CONSTRAINT IF EXISTS FK_oe_handled_staff,
    DROP COLUMN created_by_staff_id,
    DROP COLUMN handled_by_staff_id,
    ADD CONSTRAINT FK_oe_created_account FOREIGN KEY (created_by_account_id) REFERENCES account(account_id),
    ADD CONSTRAINT FK_oe_handled_account FOREIGN KEY (handled_by_account_id) REFERENCES account(account_id);

-- 3b. support_case (remove guest mode columns & guest-only rows)
ALTER TABLE support_case
    ADD COLUMN account_id            INTEGER NULL,
    ADD COLUMN handled_by_account_id INTEGER NULL;

UPDATE support_case sc
SET account_id = cm.new_account_id
FROM _mig_customer_map cm
WHERE sc.customer_id = cm.old_customer_id;

UPDATE support_case sc
SET handled_by_account_id = sm.new_account_id
FROM _mig_staff_map sm
WHERE sc.handled_by_staff_id = sm.old_staff_id;

DELETE FROM support_case WHERE account_id IS NULL;

ALTER TABLE support_case
    DROP CONSTRAINT IF EXISTS FK_sc_customer,
    DROP CONSTRAINT IF EXISTS FK_sc_staff,
    DROP CONSTRAINT IF EXISTS CK_sc_identity,
    DROP COLUMN customer_id,
    DROP COLUMN guest_name,
    DROP COLUMN guest_email,
    DROP COLUMN guest_plate,
    DROP COLUMN handled_by_staff_id,
    ALTER COLUMN account_id SET NOT NULL,
    ADD CONSTRAINT FK_sc_account         FOREIGN KEY (account_id) REFERENCES account(account_id),
    ADD CONSTRAINT FK_sc_handled_account FOREIGN KEY (handled_by_account_id) REFERENCES account(account_id);

DROP INDEX IF EXISTS IX_sc_customer;
CREATE INDEX IX_sc_account ON support_case(account_id);

-- 3c. blacklist_entry
ALTER TABLE blacklist_entry
    ADD COLUMN subject_account_id     INTEGER NULL,
    ADD COLUMN reported_by_account_id INTEGER NULL,
    ADD COLUMN reviewed_by_account_id INTEGER NULL;

UPDATE blacklist_entry bl
SET subject_account_id = cm.new_account_id
FROM _mig_customer_map cm
WHERE bl.customer_id = cm.old_customer_id;

UPDATE blacklist_entry bl
SET reported_by_account_id = sm.new_account_id
FROM _mig_staff_map sm
WHERE bl.reported_by_staff_id = sm.old_staff_id;

UPDATE blacklist_entry bl
SET reviewed_by_account_id = sm.new_account_id
FROM _mig_staff_map sm
WHERE bl.reviewed_by_staff_id = sm.old_staff_id;

DROP INDEX IF EXISTS UQ_bl_active_cust;
ALTER TABLE blacklist_entry
    DROP CONSTRAINT IF EXISTS FK_bl_customer,
    DROP CONSTRAINT IF EXISTS FK_bl_reporter,
    DROP CONSTRAINT IF EXISTS FK_bl_reviewer,
    DROP CONSTRAINT IF EXISTS CK_bl_identifier,
    DROP CONSTRAINT IF EXISTS CK_bl_source_rule,
    DROP COLUMN customer_id,
    DROP COLUMN reported_by_staff_id,
    DROP COLUMN reviewed_by_staff_id,
    ALTER COLUMN reported_by_account_id SET NOT NULL,
    ADD CONSTRAINT FK_bl_subject     FOREIGN KEY (subject_account_id)     REFERENCES account(account_id),
    ADD CONSTRAINT FK_bl_reporter    FOREIGN KEY (reported_by_account_id) REFERENCES account(account_id),
    ADD CONSTRAINT FK_bl_reviewer    FOREIGN KEY (reviewed_by_account_id) REFERENCES account(account_id),
    ADD CONSTRAINT CK_bl_identifier  CHECK (subject_account_id IS NOT NULL OR subject_email IS NOT NULL OR subject_plate IS NOT NULL),
    ADD CONSTRAINT CK_bl_source_rule CHECK (entry_type IN ('MANUAL', 'REPORTED') AND reported_by_account_id IS NOT NULL);

CREATE UNIQUE INDEX UQ_bl_active_subject
    ON blacklist_entry(subject_account_id)
    WHERE subject_account_id IS NOT NULL AND status = 'ACTIVE';

-- 3d. audit_log
ALTER TABLE audit_log ADD COLUMN account_id INTEGER NULL;

UPDATE audit_log al
SET account_id = sm.new_account_id
FROM _mig_staff_map sm
WHERE al.staff_id = sm.old_staff_id;

ALTER TABLE audit_log
    DROP CONSTRAINT IF EXISTS FK_audit_log_staff,
    DROP COLUMN staff_id,
    ADD CONSTRAINT FK_audit_log_account FOREIGN KEY (account_id) REFERENCES account(account_id);

-- 3e. system_notification (collapsed to a single account_id FK)
ALTER TABLE system_notification ADD COLUMN account_id INTEGER NULL;

UPDATE system_notification sn
SET account_id = cm.new_account_id
FROM _mig_customer_map cm
WHERE sn.customer_id = cm.old_customer_id;

UPDATE system_notification sn
SET account_id = sm.new_account_id
FROM _mig_staff_map sm
WHERE sn.staff_id = sm.old_staff_id;

UPDATE system_notification
SET target_role = 'ADMIN'
WHERE target_role IN ('STAFF', 'MANAGER');

DROP INDEX IF EXISTS IX_sn_customer;
DROP INDEX IF EXISTS IX_sn_staff;
ALTER TABLE system_notification
    DROP CONSTRAINT IF EXISTS FK_sn_customer,
    DROP CONSTRAINT IF EXISTS FK_sn_staff,
    DROP CONSTRAINT IF EXISTS CK_sn_target,
    DROP COLUMN customer_id,
    DROP COLUMN staff_id,
    ALTER COLUMN target_role TYPE VARCHAR(20),
    ADD CONSTRAINT FK_sn_account FOREIGN KEY (account_id) REFERENCES account(account_id) ON DELETE CASCADE,
    ADD CONSTRAINT CK_sn_target  CHECK (
        (target_role = 'USER' AND account_id IS NOT NULL) OR
        (target_role IN ('ALL', 'CUSTOMER', 'PARKING_OWNER', 'ADMIN') AND account_id IS NULL AND is_read = FALSE)
    );

CREATE INDEX IX_sn_account ON system_notification(account_id, created_at DESC)
    WHERE account_id IS NOT NULL;

-- Drop temporary migration maps and legacy identity tables
DROP TABLE _mig_customer_map;
DROP TABLE _mig_staff_map;
DROP TABLE staff CASCADE;
DROP TABLE customer CASCADE;

-- 4. Vehicle Type Lookup
CREATE TABLE vehicle_type (
    vehicle_type_id SMALLINT GENERATED BY DEFAULT AS IDENTITY NOT NULL,
    code            VARCHAR(30) NOT NULL,
    display_name    VARCHAR(60) NOT NULL,
    icon_name       VARCHAR(40) NOT NULL DEFAULT 'bi-car-front-fill',
    sort_order      SMALLINT    NOT NULL DEFAULT 0,
    is_active       BOOLEAN     NOT NULL DEFAULT TRUE,
    CONSTRAINT PK_vehicle_type      PRIMARY KEY (vehicle_type_id),
    CONSTRAINT UQ_vehicle_type_code UNIQUE (code),
    CONSTRAINT CK_vehicle_type_code CHECK (code = UPPER(BTRIM(code)))
);

INSERT INTO vehicle_type (code, display_name, icon_name, sort_order) VALUES
    ('MOTORBIKE',     'Motorbike / Scooter', 'bi-bicycle',               1),
    ('BICYCLE',       'Bicycle',             'bi-bicycle',               2),
    ('CAR_4_SEAT',    '4-Seat Car / Sedan',  'bi-car-front-fill',        3),
    ('CAR_7_SEAT',    '7-Seat Car / SUV',    'bi-car-front',             4),
    ('ELECTRIC_BIKE', 'Electric Bike',       'bi-lightning-charge-fill', 5),
    ('ELECTRIC_CAR',  'Electric Car (EV)',   'bi-ev-front-fill',         6),
    ('VAN_TRUCK',     'Van / Light Truck',   'bi-truck',                 7);

-- 5. Parking Plots (owned by account rows with account_type = 'PARKING_OWNER' and profile_completed = TRUE)
CREATE TABLE parking_plot (
    plot_id                 INTEGER GENERATED BY DEFAULT AS IDENTITY NOT NULL,
    owner_account_id        INTEGER       NOT NULL,
    name                    VARCHAR(150)  NOT NULL,
    address_line            VARCHAR(255)  NOT NULL,
    ward_district           VARCHAR(120)  NULL,
    city                    VARCHAR(80)   NOT NULL,
    latitude                NUMERIC(9,6)  NOT NULL,
    longitude               NUMERIC(9,6)  NOT NULL,
    total_capacity          INTEGER       NULL,
    operating_hours         VARCHAR(120)  NULL,
    is_open_24h             BOOLEAN       NOT NULL DEFAULT FALSE,
    contact_phone           VARCHAR(20)   NULL,
    additional_info         VARCHAR(2000) NULL,
    status                  VARCHAR(20)   NOT NULL DEFAULT 'PUBLISHED',
    moderation_note         VARCHAR(1000) NULL,
    moderated_by_account_id INTEGER       NULL,
    published_at            TIMESTAMP(0)  NULL,
    created_at              TIMESTAMP(0)  NOT NULL DEFAULT LOCALTIMESTAMP(0),
    updated_at              TIMESTAMP(0)  NOT NULL DEFAULT LOCALTIMESTAMP(0),
    CONSTRAINT PK_parking_plot        PRIMARY KEY (plot_id),
    CONSTRAINT FK_pp_owner            FOREIGN KEY (owner_account_id)        REFERENCES account(account_id),
    CONSTRAINT FK_pp_moderated_acc    FOREIGN KEY (moderated_by_account_id) REFERENCES account(account_id),
    CONSTRAINT CK_pp_latitude         CHECK (latitude BETWEEN -90.000000 AND 90.000000),
    CONSTRAINT CK_pp_longitude        CHECK (longitude BETWEEN -180.000000 AND 180.000000),
    CONSTRAINT CK_pp_capacity         CHECK (total_capacity IS NULL OR total_capacity > 0),
    CONSTRAINT CK_pp_status           CHECK (status IN ('DRAFT', 'PUBLISHED', 'PAUSED', 'SUSPENDED', 'ARCHIVED'))
);

CREATE OR REPLACE FUNCTION fn_check_parking_plot_owner()
RETURNS TRIGGER AS $$
DECLARE
    v_type VARCHAR(20);
    v_completed BOOLEAN;
BEGIN
    SELECT account_type, profile_completed
    INTO v_type, v_completed
    FROM account
    WHERE account_id = NEW.owner_account_id;

    IF v_type IS DISTINCT FROM 'PARKING_OWNER' THEN
        RAISE EXCEPTION 'owner_account_id % must belong to a PARKING_OWNER account', NEW.owner_account_id;
    END IF;

    IF NEW.status <> 'ARCHIVED' AND NOT v_completed THEN
        RAISE EXCEPTION 'Owner account % must complete account setup before creating or updating parking plots', NEW.owner_account_id;
    END IF;

    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_parking_plot_owner_check
    BEFORE INSERT OR UPDATE OF owner_account_id, status ON parking_plot
    FOR EACH ROW EXECUTE FUNCTION fn_check_parking_plot_owner();

CREATE INDEX IX_parking_plot_owner      ON parking_plot(owner_account_id, status, updated_at DESC);
CREATE INDEX IX_parking_plot_map_bounds ON parking_plot(status, latitude, longitude)
    WHERE status = 'PUBLISHED';
CREATE INDEX IX_parking_plot_city       ON parking_plot(LOWER(city), status);

-- 6. Allowed Vehicle Types & Fee Schedule per Plot (Strict 3NF)
CREATE TABLE parking_plot_vehicle_fee (
    plot_fee_id     INTEGER GENERATED BY DEFAULT AS IDENTITY NOT NULL,
    plot_id         INTEGER       NOT NULL,
    vehicle_type_id SMALLINT      NOT NULL,
    capacity        INTEGER       NULL,
    pricing_model   VARCHAR(20)   NOT NULL DEFAULT 'HOURLY',
    base_fee        NUMERIC(12,0) NOT NULL DEFAULT 0,
    extra_hour_fee  NUMERIC(12,0) NULL,
    daily_max_fee   NUMERIC(12,0) NULL,
    overnight_fee   NUMERIC(12,0) NULL,
    monthly_fee     NUMERIC(12,0) NULL,
    currency        VARCHAR(10)   NOT NULL DEFAULT 'VND',
    fee_note        VARCHAR(255)  NULL,
    is_active       BOOLEAN       NOT NULL DEFAULT TRUE,
    CONSTRAINT PK_parking_plot_vehicle_fee PRIMARY KEY (plot_fee_id),
    CONSTRAINT FK_ppvf_plot                FOREIGN KEY (plot_id) REFERENCES parking_plot(plot_id) ON DELETE CASCADE,
    CONSTRAINT FK_ppvf_vehicle_type        FOREIGN KEY (vehicle_type_id) REFERENCES vehicle_type(vehicle_type_id),
    CONSTRAINT UQ_ppvf_plot_vehicle_type   UNIQUE (plot_id, vehicle_type_id),
    CONSTRAINT CK_ppvf_capacity            CHECK (capacity IS NULL OR capacity > 0),
    CONSTRAINT CK_ppvf_pricing_model       CHECK (pricing_model IN ('HOURLY', 'FLAT_PER_ENTRY', 'DAILY', 'FREE')),
    CONSTRAINT CK_ppvf_fees_non_negative   CHECK (
        base_fee >= 0
        AND (extra_hour_fee IS NULL OR extra_hour_fee >= 0)
        AND (daily_max_fee IS NULL OR daily_max_fee >= 0)
        AND (overnight_fee IS NULL OR overnight_fee >= 0)
        AND (monthly_fee IS NULL OR monthly_fee >= 0)
    )
);

CREATE INDEX IX_ppvf_plot        ON parking_plot_vehicle_fee(plot_id) WHERE is_active = TRUE;
CREATE INDEX IX_ppvf_vehicle_fee ON parking_plot_vehicle_fee(vehicle_type_id, base_fee) WHERE is_active = TRUE;

-- 7. Plot Amenities (1NF/3NF Tag Table)
CREATE TABLE parking_plot_amenity (
    plot_id      INTEGER     NOT NULL,
    amenity_code VARCHAR(30) NOT NULL,
    CONSTRAINT PK_parking_plot_amenity PRIMARY KEY (plot_id, amenity_code),
    CONSTRAINT FK_ppa_plot             FOREIGN KEY (plot_id) REFERENCES parking_plot(plot_id) ON DELETE CASCADE,
    CONSTRAINT CK_ppa_code             CHECK (amenity_code IN (
        'COVERED', 'CCTV', 'SECURITY_24_7', 'EV_CHARGING',
        'LIGHTING', 'WHEELCHAIR_ACCESS', 'CAR_WASH', 'CASHLESS_PAYMENT'
    ))
);

-- 8. Plot Photos (Optional Cover & Gallery)
CREATE TABLE parking_plot_photo (
    photo_id        INTEGER GENERATED BY DEFAULT AS IDENTITY NOT NULL,
    plot_id         INTEGER      NOT NULL,
    file_name       VARCHAR(255) NOT NULL,
    file_path       VARCHAR(500) NOT NULL,
    file_type       VARCHAR(50)  NOT NULL,
    file_size_bytes INTEGER      NOT NULL,
    is_cover        BOOLEAN      NOT NULL DEFAULT FALSE,
    sort_order      SMALLINT     NOT NULL DEFAULT 0,
    uploaded_at     TIMESTAMP(0) NOT NULL DEFAULT LOCALTIMESTAMP(0),
    CONSTRAINT PK_parking_plot_photo PRIMARY KEY (photo_id),
    CONSTRAINT FK_ppp_plot           FOREIGN KEY (plot_id) REFERENCES parking_plot(plot_id) ON DELETE CASCADE,
    CONSTRAINT CK_ppp_size           CHECK (file_size_bytes > 0)
);

CREATE INDEX IX_ppp_plot ON parking_plot_photo(plot_id, sort_order);

-- 9. System Config Keys for Profile & Parking Image Upload Policies
ALTER TABLE system_config
    ALTER COLUMN config_value TYPE VARCHAR(255);

INSERT INTO system_config (config_key, config_value) VALUES
    ('PARKING_IMAGE_MAX_SIZE_MB',    '5'),
    ('PROFILE_IMAGE_MAX_SIZE_MB',    '5'),
    ('PARKING_IMAGE_ALLOWED_TYPES',  '.jpg,.jpeg,.png,.webp'),
    ('PROFILE_IMAGE_ALLOWED_TYPES',  '.jpg,.jpeg,.png,.webp'),
    ('PARKING_IMAGE_MAX_COUNT',      '5')
ON CONFLICT (config_key) DO NOTHING;
```

### 5.3 Seed Data Synchronization & Mock Data Blueprint ([MainParkingDB_SeedData.sql](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/database/db/MainParkingDB_SeedData.sql))

Update [MainParkingDB.sql](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/database/db/MainParkingDB.sql) to mirror the 13-table schema (`account` + 7 governance tables + 5 parking setup tables), widen `system_config.config_value` to `VARCHAR(255)`, and set `parking_plot.moderation_note` to `VARCHAR(1000)`. Update [MainParkingDB_SeedData.sql](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/database/db/MainParkingDB_SeedData.sql) with a complete, realistic mock dataset across all 13 tables so local development, `/map` browsing, fee calculation, owner onboarding gates, and Admin moderation work immediately out of the box:

#### 5.3.1 Mock Data Coverage Matrix (All 13 Tables)

| # | Table | Mock Data Scope & Purpose |
| --- | --- | --- |
| 0 | **DAG Reset** | Update `TRUNCATE TABLE ... RESTART IDENTITY CASCADE` to clear all 13 tables (`parking_plot_photo`, `parking_plot_amenity`, `parking_plot_vehicle_fee`, `parking_plot`, `vehicle_type`, `system_notification`, `system_config`, `audit_log`, `blacklist_entry`, `case_attachment`, `support_case`, `operational_exception`, `account`). |
| 1 | `account` (`ADMIN`) | **4 `ACTIVE` Admin accounts** (`profile_completed = TRUE`) preserving the 4 team admin emails (`baondq47@gmail.com`, `phamankhangcm@gmail.com`, `quocbaophulong@gmail.com`, `dphamtung123@gmail.com`) with PBKDF2 password hashes. Remove all legacy `MANAGER`, `STAFF`, and `ATTENDANT` rows. |
| 2 | `account` (`PARKING_OWNER`) | **5 Parking Owner accounts** covering every owner lifecycle state: **3 `ACTIVE` completed owners** (`profile_completed = TRUE`, full `phone`, `business_name`, `identity_card`, `address`, `support_email`, `description`), **1 `ACTIVE` incomplete owner** (`profile_completed = FALSE`, missing business/ID/address to test `OwnerProfileGuard` & `403 OWNER_PROFILE_INCOMPLETE`), and **1 `INACTIVE` completed owner** (to verify the Map Visibility Invariant hides plots of inactive owners). |
| 3 | `account` (`CUSTOMER`) | **Deduplicated Registered Customers** (`profile_completed = TRUE`, zero `GUEST` rows): deduplicate the 4 overlapping emails (`baondq47@gmail.com`, `phamankhangcm@gmail.com`, `quocbaophulong@gmail.com`, `dphamtung123@gmail.com`) by assigning unique customer emails (e.g., `cust001@gmail.com`..`cust004@gmail.com`), standardize `password_hash` to valid PBKDF2 hashes, and include **1 `LOCKED` / `SUSPENDED` customer** for auth lockout testing. |
| 4 | `system_config` | Retain the **9 existing keys** + seed the **5 new image policy keys** (`PARKING_IMAGE_MAX_SIZE_MB = '5'`, `PROFILE_IMAGE_MAX_SIZE_MB = '5'`, `PARKING_IMAGE_ALLOWED_TYPES = '.jpg,.jpeg,.png,.webp'`, `PROFILE_IMAGE_ALLOWED_TYPES = '.jpg,.jpeg,.png,.webp'`, `PARKING_IMAGE_MAX_COUNT = '5'`). |
| 5 | `vehicle_type` | Seed all **7 active lookup types** (`1: MOTORBIKE`, `2: BICYCLE`, `3: CAR_4_SEAT`, `4: CAR_7_SEAT`, `5: ELECTRIC_BIKE`, `6: ELECTRIC_CAR`, `7: VAN_TRUCK`) matching `V3`. |
| 6 | `parking_plot` | Seed **11 realistic Ho Chi Minh City parking plots** covering every status in Section 4.2: **6 `PUBLISHED`** plots under active owners across District 1, District 3, Binh Thanh, District 7, Thu Duc City (High-Tech Park), and Tan Binh (Airport) with accurate coordinates (`latitude`/`longitude`), mix of `is_open_24h = TRUE/FALSE`, capacities, and rich `additional_info`; **1 `DRAFT`** plot; **1 `PAUSED`** plot; **1 `SUSPENDED`** plot (with `moderated_by_account_id` + `moderation_note`); **1 `ARCHIVED`** plot; plus **1 `PUBLISHED`** plot under the `INACTIVE` owner to verify map-visibility filtering. |
| 7 | `parking_plot_vehicle_fee` | Seed **20–24 fee rules** spanning all 4 `pricing_model` types (`HOURLY` with `extra_hour_fee` & `daily_max_fee`, `FLAT_PER_ENTRY` with `overnight_fee`, `DAILY`, and `FREE` with `base_fee = 0`) plus `monthly_fee` and `fee_note` so `/map` filters and `POST .../calculate-fee` exercise every calculation branch. |
| 8 | `parking_plot_amenity` | Seed **25–30 amenity mappings** covering all 8 allowed codes (`COVERED`, `CCTV`, `SECURITY_24_7`, `EV_CHARGING`, `LIGHTING`, `WHEELCHAIR_ACCESS`, `CAR_WASH`, `CASHLESS_PAYMENT`) so every amenity filter on `/map` returns matching plots. |
| 9 | `parking_plot_photo` | Seed **6–10 sample cover & gallery records** (`is_cover = TRUE` at `sort_order = 0`, `file_path = '/storage/parking_image/{plotId}/cover.jpg'`) paired with sample placeholder image assets in [storage/parking_image](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/storage/parking_image) so plot drawers and cards render photos cleanly. |
| 10 | `support_case` & `case_attachment` | Migrate the **56 authenticated customer feedback rows** (`case_id` 1–56) to `account_id` + `handled_by_account_id` (`ADMIN`); **remove the 18 legacy guest feedback rows** (`case_id` 57–74) and their guest-only attachments (`attachment_id` 12–15) so `account_id NOT NULL` holds. |
| 11 | `blacklist_entry` | Remap `reported_by_account_id` and `reviewed_by_account_id` to seeded `ADMIN` `account_id`s (and optionally link `subject_account_id` on an entry). |
| 12 | `operational_exception` & `audit_log` | Seed sample `ADMIN` governance entries (e.g., `SUSPEND_PARKING_PLOT` for the seeded `SUSPENDED` plot and `UPDATE_SYSTEM_CONFIG` for image policies) linked to `account_id`. |
| 13 | `system_notification` | Keep the `ALL` system announcement + add role broadcasts (`PARKING_OWNER`, `CUSTOMER`, `ADMIN`) and a targeted `USER` notification (`account_id = <owner of SUSPENDED plot>`) referencing the moderated plot. |
| 14 | **Sequence Sync** | Retain the dynamic `DO $$ ... setval(...)` block at the bottom of `MainParkingDB_SeedData.sql` so all 13 identity sequences advance past `MAX(pk)`. |

#### 5.3.2 Mock Parking Setup Seed Data Blueprint (SQL Excerpt for `MainParkingDB_SeedData.sql`)

```sql
-- Sample Parking Owners (account_id 5..9; Admins occupy 1..4, Customers start at 10+)
INSERT INTO account (
    account_id, account_type, name, email, phone, password_hash,
    identity_card, address, business_name, support_email, description,
    profile_completed, profile_completed_at, status
) VALUES
    (5, 'PARKING_OWNER', 'Tran Minh Quan',  'owner.saigon@smartparking.vn',  '0901112233', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079088001001', '45 Le Loi, District 1, Ho Chi Minh City',        'Saigon Central Parking Co.',   'support@saigonparking.vn', 'Multi-level covered parking across central HCMC.', TRUE,  LOCALTIMESTAMP(0), 'ACTIVE'),
    (6, 'PARKING_OWNER', 'Le Thi Thu Ha',   'owner.thuduc@smartparking.vn',  '0902223344', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079089001002', '120 D1 Street, High-Tech Park, Thu Duc City',    'Thu Duc Hi-Tech Park Garage',  'help@thuducpark.vn',       '24/7 motorbike, sedan, and EV charging hub.',      TRUE,  LOCALTIMESTAMP(0), 'ACTIVE'),
    (7, 'PARKING_OWNER', 'Nguyen Hoang Nam','owner.phumyhung@smartparking.vn','0903334455','PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079091001003', '88 Nguyen Van Linh, District 7, Ho Chi Minh City','South Saigon Mobility Hub',   'care@southsaigonpark.vn',  'Spacious car & SUV lots near Phu My Hung.',        TRUE,  LOCALTIMESTAMP(0), 'ACTIVE'),
    (8, 'PARKING_OWNER', 'Pham Gia Huy',    'owner.pending@smartparking.vn', NULL,         'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', NULL,           NULL,                                             NULL,                           NULL,                       NULL,                                               FALSE, NULL,              'ACTIVE'),
    (9, 'PARKING_OWNER', 'Vo Thanh Tung',   'owner.inactive@smartparking.vn','0904445566', 'PBKDF2$120000$ldpJgh2cAn0zKZPVCAmkdg==$dkNu7e9JWTGJlK8zdFxvDfPWtx2sOac+q65hQWGAg8g=', '079087001004', '12 Cong Hoa, Tan Binh, Ho Chi Minh City',        'Airport Express Lot (Paused)', 'ops@airportlot.vn',        'Inactive owner account for visibility tests.',     TRUE,  LOCALTIMESTAMP(0), 'INACTIVE');

-- Sample Parking Plots (PUBLISHED, DRAFT, PAUSED, SUSPENDED, ARCHIVED + inactive-owner plot)
INSERT INTO parking_plot (
    plot_id, owner_account_id, name, address_line, ward_district, city,
    latitude, longitude, total_capacity, operating_hours, is_open_24h,
    contact_phone, additional_info, status, moderation_note, moderated_by_account_id, published_at
) VALUES
    (1, 5, 'Ben Thanh Underground Parking',     '45 Le Loi Boulevard',             'Ben Nghe, District 1',         'Ho Chi Minh City', 10.772540, 106.698020, 220, '24/7',               TRUE,  '0901112233', 'Enter via Pasteur ramp. 2.1m max clearance. VietQR accepted at exit.',               'PUBLISHED', NULL, NULL, LOCALTIMESTAMP(0) - INTERVAL '14 days'),
    (2, 5, 'Nguyen Hue Walking Street Garage',  '18 Ton That Thiep',               'Ben Nghe, District 1',         'Ho Chi Minh City', 10.774120, 106.703410, 150, '06:00 - 23:30 Daily',FALSE, '0901112233', 'Motorbike & bicycle zone on B1; 4-seat cars on B2. Free helmet check.',              'PUBLISHED', NULL, NULL, LOCALTIMESTAMP(0) - INTERVAL '12 days'),
    (3, 6, 'Saigon Hi-Tech Safe Parking',       '120 D1 Street, High-Tech Park',   'Tang Nhon Phu, Thu Duc City',  'Ho Chi Minh City', 10.841250, 106.809920, 180, '24/7',               TRUE,  '0902223344', 'Gate B next to pharmacy. Dedicated EV fast-charging bays & 24/7 CCTV.',              'PUBLISHED', NULL, NULL, LOCALTIMESTAMP(0) - INTERVAL '10 days'),
    (4, 6, 'Landmark 81 Riverside Lot',         '208 Nguyen Huu Canh',             'Ward 22, Binh Thanh',          'Ho Chi Minh City', 10.794890, 106.721850, 300, '24/7',               TRUE,  '0902223344', 'Basement B2/B3. Direct elevator access to park & mall. Daily cap applies.',          'PUBLISHED', NULL, NULL, LOCALTIMESTAMP(0) - INTERVAL '8 days'),
    (5, 7, 'Crescent Mall South Garage',        '101 Ton Dat Tien',                'Tan Phu, District 7',          'Ho Chi Minh City', 10.728950, 106.718620, 260, '07:00 - 22:30 Daily',FALSE, '0903334455', 'Free bicycle parking. Wide SUV & van lanes on Ground Floor.',                        'PUBLISHED', NULL, NULL, LOCALTIMESTAMP(0) - INTERVAL '6 days'),
    (6, 7, 'Tan Son Nhat Airport Overnight Hub','60 Truong Son Street',            'Ward 2, Tan Binh',             'Ho Chi Minh City', 10.813420, 106.664180, 140, '24/7',               TRUE,  '0903334455', '3-minute walk to Domestic Terminal. Flat daily rate for multi-day travelers.',       'PUBLISHED', NULL, NULL, LOCALTIMESTAMP(0) - INTERVAL '4 days'),
    (7, 5, 'Turtle Lake Draft Lot',             '12 Pham Ngoc Thach',              'Vo Thi Sau, District 3',       'Ho Chi Minh City', 10.782710, 106.695930,  90, '06:00 - 22:00 Daily',FALSE, '0901112233', 'Draft listing awaiting final fee confirmation.',                                     'DRAFT',     NULL, NULL, NULL),
    (8, 6, 'Thao Dien Weekend Lot (Paused)',    '25 Xuan Thuy',                    'Thao Dien, Thu Duc City',      'Ho Chi Minh City', 10.803540, 106.733610,  75, '07:00 - 23:00 Daily',FALSE, '0902223344', 'Temporarily paused for roof maintenance.',                                           'PAUSED',    NULL, NULL, LOCALTIMESTAMP(0) - INTERVAL '20 days'),
    (9, 7, 'District 5 Market Annex Lot',       '150 Hung Vuong',                  'Ward 9, District 5',           'Ho Chi Minh City', 10.757920, 106.668450,  60, '05:30 - 21:30 Daily',FALSE, '0903334455', 'Near An Dong Market.',                                                               'SUSPENDED', 'Suspended pending fire-safety clearance verification.', 1, LOCALTIMESTAMP(0) - INTERVAL '25 days'),
    (10, 5,'Old Wharf Archived Lot',            '5 Ton Duc Thang',                 'Ben Nghe, District 1',         'Ho Chi Minh City', 10.779850, 106.706190,  50, '06:00 - 20:00 Daily',FALSE, '0901112233', 'Decommissioned lot.',                                                                'ARCHIVED',  NULL, NULL, LOCALTIMESTAMP(0) - INTERVAL '60 days'),
    (11, 9,'Cong Hoa Inactive-Owner Lot',       '12 Cong Hoa Street',              'Ward 4, Tan Binh',             'Ho Chi Minh City', 10.801210, 106.652840,  80, '06:00 - 22:00 Daily',FALSE, '0904445566', 'Hidden from /map because owner_account_id = 9 has status = INACTIVE.',               'PUBLISHED', NULL, NULL, LOCALTIMESTAMP(0) - INTERVAL '30 days');

-- Sample Vehicle Fees covering HOURLY, FLAT_PER_ENTRY, DAILY, and FREE models
INSERT INTO parking_plot_vehicle_fee (
    plot_id, vehicle_type_id, capacity, pricing_model, base_fee, extra_hour_fee,
    daily_max_fee, overnight_fee, monthly_fee, currency, fee_note
) VALUES
    (1, 1, 140, 'FLAT_PER_ENTRY',   5000,   NULL,    NULL,  15000,  150000, 'VND', '5,000 VND daytime entry; 15,000 VND overnight'),
    (1, 3,  60, 'HOURLY',          25000,  20000,  180000,   NULL, 2200000, 'VND', 'First hour 25k, extra 20k/h, capped at 180k/day'),
    (1, 4,  20, 'HOURLY',          30000,  25000,  220000,   NULL, 2600000, 'VND', 'SUV / 7-seat basement bay'),
    (2, 1, 110, 'FLAT_PER_ENTRY',   6000,   NULL,    NULL,  20000,  180000, 'VND', 'Central District 1 motorbike rate'),
    (2, 2,  20, 'FREE',                0,   NULL,    NULL,   NULL,    NULL, 'VND', 'Complimentary bicycle rack'),
    (2, 3,  20, 'HOURLY',          30000,  25000,  200000,   NULL,    NULL, 'VND', 'Short-term sedan parking'),
    (3, 1,  90, 'FLAT_PER_ENTRY',   5000,   NULL,    NULL,  15000,  120000, 'VND', 'Flat 5,000 VND per daytime entry'),
    (3, 3,  50, 'HOURLY',          20000,  15000,  150000,   NULL, 1500000, 'VND', 'First hour 20k; 15k each additional hour'),
    (3, 5,  20, 'FLAT_PER_ENTRY',   5000,   NULL,    NULL,  15000,  120000, 'VND', 'Electric bike charging outlet available'),
    (3, 6,  20, 'HOURLY',          25000,  20000,  180000,   NULL, 1800000, 'VND', 'Includes EV bay access (charging billed separately)'),
    (4, 1, 160, 'FLAT_PER_ENTRY',   5000,   NULL,    NULL,  15000,  150000, 'VND', 'Basement B2 motorbike zone'),
    (4, 3, 100, 'HOURLY',          20000,  15000,  160000,   NULL, 1900000, 'VND', 'Mall & riverside visitors'),
    (4, 6,  40, 'HOURLY',          20000,  15000,  160000,   NULL, 1900000, 'VND', 'EV charging stations on B3'),
    (5, 2,  40, 'FREE',                0,   NULL,    NULL,   NULL,    NULL, 'VND', 'Free bicycle parking near South Gate'),
    (5, 3, 120, 'HOURLY',          15000,  10000,  120000,   NULL, 1400000, 'VND', '4-seat sedan rate'),
    (5, 4,  70, 'HOURLY',          20000,  15000,  150000,   NULL, 1700000, 'VND', '7-seat SUV rate'),
    (5, 7,  30, 'DAILY',          120000,   NULL,    NULL,   NULL, 2500000, 'VND', 'Ground floor van / light truck bay'),
    (6, 3,  90, 'DAILY',          100000,   NULL,    NULL,   NULL, 2000000, 'VND', 'Flat 100,000 VND per 24h day for airport trips'),
    (6, 4,  50, 'DAILY',          130000,   NULL,    NULL,   NULL, 2400000, 'VND', 'Flat 130,000 VND per 24h day for SUVs'),
    (8, 1,  50, 'FLAT_PER_ENTRY',   5000,   NULL,    NULL,   NULL,    NULL, 'VND', 'Paused lot motorbike rate'),
    (9, 1,  60, 'FLAT_PER_ENTRY',   5000,   NULL,    NULL,   NULL,    NULL, 'VND', 'Suspended lot motorbike rate'),
    (11, 1, 80, 'FLAT_PER_ENTRY',   5000,   NULL,    NULL,   NULL,    NULL, 'VND', 'Inactive-owner visibility test rate');

-- Sample Amenities across all 8 codes
INSERT INTO parking_plot_amenity (plot_id, amenity_code) VALUES
    (1, 'COVERED'), (1, 'CCTV'), (1, 'SECURITY_24_7'), (1, 'LIGHTING'), (1, 'CASHLESS_PAYMENT'),
    (2, 'COVERED'), (2, 'CCTV'), (2, 'LIGHTING'), (2, 'CASHLESS_PAYMENT'),
    (3, 'COVERED'), (3, 'CCTV'), (3, 'SECURITY_24_7'), (3, 'EV_CHARGING'), (3, 'CASHLESS_PAYMENT'),
    (4, 'COVERED'), (4, 'CCTV'), (4, 'SECURITY_24_7'), (4, 'EV_CHARGING'), (4, 'WHEELCHAIR_ACCESS'), (4, 'CASHLESS_PAYMENT'),
    (5, 'COVERED'), (5, 'CCTV'), (5, 'LIGHTING'), (5, 'WHEELCHAIR_ACCESS'), (5, 'CAR_WASH'), (5, 'CASHLESS_PAYMENT'),
    (6, 'CCTV'), (6, 'SECURITY_24_7'), (6, 'LIGHTING'), (6, 'CAR_WASH'), (6, 'CASHLESS_PAYMENT');
```

---

## 6. Backend Architecture & Refactoring Plan (Spring Boot 4.2.0 / Java 25)

### 6.1 Two-Zone Unified Security Architecture ([SecurityConfig.java](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/backend/src/main/java/com/parking_service/parking_service/common/config/SecurityConfig.java))

Because Guest Mode is removed for customer services while `/map` remains viewable to unauthenticated visitors, collapse the legacy 3-chain / dual-cookie configuration into **2 clean security chains**:

| Order | Matcher | Filter / Authority | Token Sources | Notes |
| --- | --- | --- | --- | --- |
| `@Order(1)` | `/api/v1/auth/**`, `/api/v1/public/parking-plots/**`, `/api/v1/public/vehicle-types`, `/api/v1/public/config`, `/api/v1/public/health`, `/uploads/**`, `/storage/profile_image/**`, `/storage/parking_image/**` | `permitAll()` | N/A | Allows authentication, **read-only** public parking map plot listing/detail (`GET`) & fee estimation (`POST .../calculate-fee`), vehicle type filters, public config, and static image assets from [storage/profile_image](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/storage/profile_image) & [storage/parking_image](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/storage/parking_image). **Excludes** feedback, geocoding, and account/owner/admin endpoints. |
| `@Order(2)` | `/api/v1/**` | `AccountTokenAuthenticationFilter` -> `authenticated()` + `@PreAuthorize` | `Authorization: Bearer`, `SP_AUTH` cookie, `?token=` | Fail-closed single realm for **`ROLE_CUSTOMER`**, **`ROLE_PARKING_OWNER`**, and **`ROLE_ADMIN`**. Unauthenticated requests to `/api/v1/geocode*`, `/api/v1/customer/**`, `/api/v1/owner/**`, `/api/v1/admin/**`, or `/api/v1/me/**` receive `401 Unauthorized`. |

- **Removed Security & Anonymous Components**:
  - Remove the separate customer session cookie and `CustomerTokenAuthenticationFilter` / `CustomerPrincipal` / `StaffTokenAuthenticationFilter` / `StaffPrincipal`.
  - Retire `POST /api/v1/public/feedback` (guest feedback submission) and anonymous `POST /api/v1/public/blacklist-check` (blacklist checks stay behind `ADMIN` auth and internal server-side checks).

### 6.2 Existing Backend Files to Refactor / Consolidate

| Area / File | Required Changes |
| --- | --- |
| [AppProperties.java](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/backend/src/main/java/com/parking_service/parking_service/common/config/AppProperties.java), [WebMvcConfig.java](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/backend/src/main/java/com/parking_service/parking_service/common/config/WebMvcConfig.java), [application.yaml](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/backend/src/main/resources/application.yaml) | Extend `AppProperties.Storage` with `profileImageDir` (`${SMARTPARKING_PROFILE_IMAGE_DIR:../storage/profile_image}`) and `parkingImageDir` (`${SMARTPARKING_PARKING_IMAGE_DIR:../storage/parking_image}`). Register `/storage/profile_image/**` and `/storage/parking_image/**` resource handlers in `WebMvcConfig.java` alongside `/uploads/**`. |
| `common/security/` ([AuthCookieSupport.java](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/backend/src/main/java/com/parking_service/parking_service/common/security/AuthCookieSupport.java), [RedisSessionService.java](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/backend/src/main/java/com/parking_service/parking_service/common/security/RedisSessionService.java), filters & principals) | Replace `StaffPrincipal` + `CustomerPrincipal` with `AccountPrincipal(Integer accountId, String accountType)`. Replace separate session filters with `AccountTokenAuthenticationFilter` accepting only `CUSTOMER`, `PARKING_OWNER`, and `ADMIN`. Standardize cookie helper on single `AUTH_COOKIE = "SP_AUTH"`. Unify Redis session keys to `sp:sess:acc:{token}`, `sp:sess:acc:idx:{accountId}`, and `sp:acc:online` (storing `{accountId}:{accountType}`). |
| [InputPatterns.java](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/backend/src/main/java/com/parking_service/parking_service/common/validation/InputPatterns.java) | Replace generic Unicode `VIETNAMESE_NAME_REGEX` (`\p{L}`) with explicit **English + Vietnamese** name validation (`ENGLISH_VIETNAMESE_NAME_REGEX`), permitting ASCII English letters (`A-Za-z`) and full Vietnamese diacritic characters (`ÀÁÂÃÈÉÊÌÍÒÓÔÕÙÚÝàáâãèéêìíòóôõùúýĂăĐđĨĩŨũƠơƯưẠ-ỹ`) with single spaces, `'`, `.`, or `-` separators while rejecting digits, emojis, and non-English/non-Vietnamese scripts. |
| `auth/` ([StaffAuthController.java](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/backend/src/main/java/com/parking_service/parking_service/auth/StaffAuthController.java), [CustomerAuthController.java](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/backend/src/main/java/com/parking_service/parking_service/auth/CustomerAuthController.java), and services) | Merge into unified `AuthController` + `AuthService` serving `/api/v1/auth/**` across `CUSTOMER`, `PARKING_OWNER`, and `ADMIN`: email/password login, Google OAuth, OTP registration (`CUSTOMER` or `PARKING_OWNER`; strictly forbid `ADMIN`), forgot/reset password, `/me`, `/refresh`, and `/logout`. Include `accountType` and `profileCompleted` in responses. |
| `account/` (consolidating legacy `staff/` and `customer/` models) | Replace `Customer.java` and `Staff.java` with a single `Account.java` entity (`@Table(name = "account")`), `AccountRepository`, `AccountSpecifications`, `AccountMapper`, `AccountService`, and `ProfileImageStorageService` (saving profile avatars to [storage/profile_image](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/storage/profile_image) using dynamic `PROFILE_IMAGE_MAX_SIZE_MB` & `PROFILE_IMAGE_ALLOWED_TYPES` from `SystemConfigService`). Expose `AccountManagementController` (`@PreAuthorize("hasRole('ADMIN')")`), `AccountSelfController` (`POST /api/v1/me/profile/picture`), `CustomerPortalController` (`@PreAuthorize("hasRole('CUSTOMER')")`), and `OwnerProfileController` (`@PreAuthorize("hasRole('PARKING_OWNER')")`). |
| `feedback/` ([SupportCase.java](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/backend/src/main/java/com/parking_service/parking_service/feedback/SupportCase.java), [FeedbackController.java](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/backend/src/main/java/com/parking_service/parking_service/feedback/FeedbackController.java), [FeedbackService.java](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/backend/src/main/java/com/parking_service/parking_service/feedback/FeedbackService.java)) | Replace `customer` and `guestName`/`guestEmail`/`guestPlate` on `SupportCase` with non-null `account` (`account_id`) and `handledByAccount`. Remove `POST /api/v1/public/feedback` and all guest fallback logic from `FeedbackService`. Restrict `/api/v1/customer/feedback` to `@PreAuthorize("hasRole('CUSTOMER')")` and `/api/v1/feedback/**` to `@PreAuthorize("hasRole('ADMIN')")`. |
| `blacklist/` ([BlacklistEntry.java](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/backend/src/main/java/com/parking_service/parking_service/blacklist/BlacklistEntry.java), [BlacklistController.java](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/backend/src/main/java/com/parking_service/parking_service/blacklist/BlacklistController.java), [PublicBlacklistController.java](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/backend/src/main/java/com/parking_service/parking_service/blacklist/PublicBlacklistController.java)) | Map `subjectAccount`, `reportedByAccount`, and `reviewedByAccount` to `Account`; set `@PreAuthorize("hasRole('ADMIN')")` on all endpoints; remove anonymous `PublicBlacklistController`. |
| [SystemConfigController.java](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/backend/src/main/java/com/parking_service/parking_service/systemconfig/SystemConfigController.java) & [SystemConfigService.java](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/backend/src/main/java/com/parking_service/parking_service/systemconfig/SystemConfigService.java) | Switch principal to `AccountPrincipal` (`hasRole('ADMIN')`). Support reading/updating `PARKING_IMAGE_MAX_SIZE_MB` (1–50 MB), `PROFILE_IMAGE_MAX_SIZE_MB` (1–50 MB), `PARKING_IMAGE_ALLOWED_TYPES` (comma-separated extensions e.g. `.png,.jpg,.jpeg,.webp`), `PROFILE_IMAGE_ALLOWED_TYPES`, and `PARKING_IMAGE_MAX_COUNT` (1–20); normalize & validate extensions against safe raster image formats (blocking `.svg`, `.html`, executables); expose all 5 keys in `GET /api/v1/public/config`. |
| `analytics/`, `audit/`, `operationalexception/`, `notification/` | Update entity relationships and native SQL joins from `staff`/`customer` to `account` (`account_id`), replace legacy role filters with `('ALL', 'CUSTOMER', 'PARKING_OWNER', 'ADMIN', 'USER')`, apply `@PreAuthorize("hasRole('ADMIN')")` on administrative routes, and allow `hasAnyRole('CUSTOMER', 'PARKING_OWNER', 'ADMIN')` on `/api/v1/me/notifications/**`. |
| [SecurityRealmIsolationTest.java](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/backend/src/test/java/com/parking_service/parking_service/common/security/SecurityRealmIsolationTest.java) | Assert `GET /api/v1/public/parking-plots` and `POST /api/v1/public/parking-plots/{plotId}/calculate-fee` work publicly while `/api/v1/geocode`, `/api/v1/customer/feedback`, `/api/v1/owner/**`, `/api/v1/admin/**`, and `/api/v1/me/profile/picture` return `401 Unauthorized`; assert `403 Forbidden` isolation across `CUSTOMER`, `PARKING_OWNER`, and `ADMIN`. |

### 6.3 Target Backend Package Layout

```text
backend/src/main/java/com/parking_service/parking_service/
├── account/
│   ├── Account.java                                # @Entity mapped to unified account table
│   ├── AccountType.java                            # Enum: CUSTOMER, PARKING_OWNER, ADMIN
│   ├── AccountRepository.java                      # JpaRepository + JpaSpecificationExecutor
│   ├── AccountSpecifications.java                  # Filter by accountType, status, profileCompleted, search q
│   ├── AccountMapper.java                          # MapStruct projections (AccountSummary, CustomerProfile, OwnerProfile)
│   ├── AccountService.java                         # Admin account lifecycle (create ADMIN/OWNER, lock/unlock, status)
│   ├── ProfileImageStorageService.java             # Saves avatars into storage/profile_image/{accountId}_{uuid}.{ext}; enforces PROFILE_IMAGE_* system_config
│   ├── AccountSelfController.java                  # /api/v1/me/profile, /api/v1/me/profile/picture, /api/v1/me/password
│   ├── AccountManagementController.java            # /api/v1/admin/accounts/** (@PreAuthorize("hasRole('ADMIN')"))
│   └── CustomerPortalController.java               # /api/v1/customer/profile (@PreAuthorize("hasRole('CUSTOMER')"))
├── auth/
│   ├── AuthController.java                         # Unified /api/v1/auth/** (login, register/otp, register, google, me, refresh, logout, forgot/reset)
│   ├── AuthService.java                            # Single-table account authentication, OTP registration & SP_AUTH issuance
│   └── dto/                                        # LoginRequest, RegisterOtpRequest, RegisterRequest, AuthResponse
├── owner/
│   ├── OwnerProfileController.java                 # GET/PUT /api/v1/owner/profile (@PreAuthorize("hasRole('PARKING_OWNER')"))
│   ├── OwnerProfileService.java                    # Validates required owner fields directly on Account -> profileCompleted = true
│   └── dto/                                        # OwnerProfileSetupRequest, OwnerAccountResponse
└── parkingplot/
    ├── VehicleType.java                            # @Entity mapped to vehicle_type
    ├── VehicleTypeRepository.java
    ├── ParkingPlot.java                            # @Entity mapped to parking_plot (owner -> Account)
    ├── ParkingPlotVehicleFee.java                  # @Entity mapped to parking_plot_vehicle_fee
    ├── ParkingPlotAmenity.java                     # @Entity mapped to parking_plot_amenity
    ├── ParkingPlotPhoto.java                       # @Entity mapped to parking_plot_photo
    ├── ParkingPlotRepository.java                  # JpaRepository + JpaSpecificationExecutor
    ├── ParkingPlotSpecifications.java              # Dynamic map query (bounds, city, q, vehicleTypeId, maxFee, open24h, amenities)
    ├── ParkingPlotMapper.java                      # MapStruct mappers (MapPlotSummary, PlotDetail, OwnerPlotDetail)
    ├── ParkingPlotService.java                     # CRUD, hard profileCompleted gate, fee validation, publish/pause/archive
    ├── ParkingPlotStorageService.java              # Saves plot photos into storage/parking_image/{plotId}/{uuid}.{ext}; enforces PARKING_IMAGE_* system_config
    ├── GeocodingService.java                       # Nominatim HTTP client + Redis 24h cache (sp:geo:*) + rate limiting
    ├── OwnerParkingPlotController.java             # /api/v1/owner/parking-plots/** (@PreAuthorize("hasRole('PARKING_OWNER')"))
    ├── ParkingMapController.java                   # Public read-only /api/v1/public/parking-plots/** (incl. calculate-fee) & /vehicle-types + auth /api/v1/geocode*
    ├── AdminParkingPlotController.java             # /api/v1/admin/parking-plots/** (@PreAuthorize("hasRole('ADMIN')"))
    ├── fee/
    │   ├── ParkingFeeCalculatorEngine.java         # Pure stateless backend fee calculation engine across pricing models
    │   ├── ParkingFeeCalculationService.java       # Loads plot & active vehicle fee rule, validates session window, invokes engine
    │   └── dto/                                    # FeeCalculationRequest, FeeCalculationResponse, FeeLineItem
    └── dto/                                        # CreateParkingPlotRequest, VehicleFeeInput, MapPlotSummary, PlotDetail, etc.
```

### 6.4 Backend Parking Fee Calculator Engine (`parkingplot/fee/`)

To ensure consistent, tamper-proof pricing for customers across map discovery and future booking/checkout workflows, all parking session price calculations execute exclusively on the backend via **`ParkingFeeCalculatorEngine`**:

1. **Architecture & Reuse**:
   - `ParkingFeeCalculatorEngine`: A pure, stateless Spring `@Component` with zero repository dependencies that computes exact fees from a `ParkingPlotVehicleFee` rule and a session window (`LocalDateTime checkInTime`, `LocalDateTime checkOutTime` or `long durationMinutes`). This keeps the math deterministic, unit-testable, and reusable by future session check-out / booking modules.
   - `ParkingFeeCalculationService`: Loads the `PUBLISHED` plot and its active `ParkingPlotVehicleFee` entry for `vehicleTypeId` (throwing `404 PLOT_NOT_FOUND` or `404 VEHICLE_FEE_NOT_FOUND`), validates the requested time window, and delegates to `ParkingFeeCalculatorEngine`.

2. **Deterministic Calculation Rules (`BigDecimal`, Whole Currency Units)**:
   - **Session Window Resolution**: Accepts either `checkInTime` + `checkOutTime` (ISO-8601 `LocalDateTime`, requiring `checkOutTime > checkInTime` and duration `<= 365` days) or `durationMinutes` (`1..525600`).
   - **`FREE`**: `totalFee = 0` with a single `FREE` breakdown item.
   - **`FLAT_PER_ENTRY`**: Starts with `baseFee`. When `overnightFee != null` and the session crosses an overnight window (each calendar-night boundary or `22:00–06:00` span when timestamps are provided), adds `overnightNights * overnightFee`.
   - **`HOURLY`**: Computes `billableHours = ceil(durationMinutes / 60.0)` (minimum 1 hour). Splits `billableHours` into sequential 24-hour day blocks (`blockHours <= 24`):
     - First block / each day block base calculation: `firstHour = baseFee` (for the first hour of the session, or each block's base rate) + `additionalHours * coalesce(extraHourFee, baseFee)`.
     - If `dailyMaxFee != null`, caps each 24-hour day block at `min(blockFee, dailyMaxFee)` and records `dailyCapSavings`.
     - If `dailyMaxFee == null` and `overnightFee != null`, adds `overnightNights * overnightFee`.
   - **`DAILY`**: Computes `billableDays = ceil(durationMinutes / 1440.0)` (minimum 1 day); `totalFee = billableDays * baseFee`.
   - **Monthly Pass Comparison**: Whenever `monthlyFee != null` and `monthlyFee > 0`, includes `monthlyFee` and `monthlyPassRecommended = (totalFee > monthlyFee)` in the response so customers see if a monthly pass is cheaper.

3. **Output Structure (`FeeCalculationResponse`)**:
   - Returns `plotId`, `vehicleTypeId`, `vehicleTypeName`, `pricingModel`, `currency`, `durationMinutes`, `billableHours`, `billableDays`, `overnightNights`, `dailyCapSavings`, `totalFee`, `monthlyFee`, `monthlyPassRecommended`, and an itemized `breakdown[]` (`{ label, quantity, unitFee, amount }`).

---

## 7. REST API Contract Specification

All responses follow [ApiResponses.java](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/backend/src/main/java/com/parking_service/parking_service/common/web/ApiResponses.java) (`{ "success": true, ... }`) and [GlobalExceptionHandler.java](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/backend/src/main/java/com/parking_service/parking_service/common/web/GlobalExceptionHandler.java), accepting JSON / `@FlexiblePayload`.

### Standard Error Envelope & HTTP Status Codes

Every non-2xx API response returns a deterministic JSON envelope so frontend forms and route guards can handle specific failures cleanly:

```json
{
  "success": false,
  "error": "INVALID_CREDENTIALS",
  "message": "Invalid email or password.",
  "fieldErrors": {
    "email": "Must be a valid email address."
  }
}
```
*(Note: `fieldErrors` is included on `400 VALIDATION_ERROR` responses; `lockedUntil` / `remainingAttempts` may accompany auth responses where applicable.)*

| HTTP Status | Meaning | Common Error Keys |
| --- | --- | --- |
| `200 OK` / `201 Created` | Request succeeded / resource created | — |
| `400 Bad Request` | Malformed input, validation failure, or missing business precondition | `VALIDATION_ERROR`, `PASSWORD_MISMATCH`, `INVALID_QUERY_PARAMS`, `INVALID_ID`, `PLOT_MISSING_VEHICLE_FEES`, `INVALID_VEHICLE_TYPE`, `MAX_PHOTOS_EXCEEDED`, `MODERATION_NOTE_REQUIRED`, `PLOT_CANNOT_RESTORE` |
| `401 Unauthorized` | Missing/expired session, wrong email or password, or invalid/expired OTP/reset token | `UNAUTHORIZED`, `SESSION_EXPIRED`, `INVALID_CREDENTIALS`, `INVALID_OR_EXPIRED_OTP`, `INVALID_OR_EXPIRED_RESET_TOKEN`, `INVALID_GOOGLE_TOKEN`, `INVALID_OR_EXPIRED_NONCE` |
| `403 Forbidden` | Valid credentials/session, but role, account state, or profile gate forbids access | `FORBIDDEN`, `FORBIDDEN_ACCOUNT_TYPE`, `ACCOUNT_LOCKED`, `ACCOUNT_INACTIVE`, `ACCOUNT_SUSPENDED`, `ACCOUNT_DELETED`, `OWNER_PROFILE_INCOMPLETE`, `PLOT_SUSPENDED_BY_ADMIN` |
| `404 Not Found` | Target account, plot, vehicle fee rule, or photo does not exist (or plot is not `PUBLISHED` publicly) | `ACCOUNT_NOT_FOUND`, `PLOT_NOT_FOUND`, `VEHICLE_FEE_NOT_FOUND`, `PHOTO_NOT_FOUND` |
| `409 Conflict` | Uniqueness collision or illegal status transition | `EMAIL_ALREADY_EXISTS`, `IDENTITY_CARD_ALREADY_EXISTS`, `DUPLICATE_VEHICLE_TYPE_IN_PLOT`, `INVALID_STATE_TRANSITION`, `PLOT_ARCHIVED_TERMINAL` |
| `413 Payload Too Large` | Uploaded image or attachment exceeds configured byte limit (`system_config`: `PARKING_IMAGE_MAX_SIZE_MB` / `PROFILE_IMAGE_MAX_SIZE_MB` / `FEEDBACK_ATTACHMENT_MAX_SIZE_MB`) | `FILE_TOO_LARGE` |
| `415 Unsupported Media Type` | File extension or MIME/signature is not in the configured allowed image/media types (`system_config`: `PARKING_IMAGE_ALLOWED_TYPES` / `PROFILE_IMAGE_ALLOWED_TYPES`) | `UNSUPPORTED_IMAGE_TYPE`, `UNSUPPORTED_MEDIA_TYPE` |
| `429 Too Many Requests` | IP or endpoint rate limit exceeded via `RedisRateLimiter` | `RATE_LIMIT_EXCEEDED` |
| `503 Service Unavailable` | SMTP mail delivery, Google OAuth verification config, or Nominatim geocoder unavailable | `MAIL_DELIVERY_FAILED`, `GOOGLE_AUTH_UNCONFIGURED`, `GEOCODER_UNAVAILABLE` |

### 7.1 Unified Auth & Registration (`/api/v1/auth/**` — Public Chain)

| Method | Endpoint | Request Body | Success Response | Error Status Codes & Error Keys |
| --- | --- | --- | --- | --- |
| `POST` | `/api/v1/auth/register/otp` | `{ name, email, accountType }` (`CUSTOMER` or `PARKING_OWNER`) | `200 OK` `{ success, message, email }` *(5m OTP TTL in `sp:otp:reg:{email}`)* | `400 VALIDATION_ERROR`; `403 FORBIDDEN_ACCOUNT_TYPE`; `409 EMAIL_ALREADY_EXISTS`; `429 RATE_LIMIT_EXCEEDED`; `503 MAIL_DELIVERY_FAILED` |
| `POST` | `/api/v1/auth/register` | `{ name, email, password, confirmPassword, otp, accountType }` *(plus optional `identityCard`, `address` for `CUSTOMER`)* | `201 Created` + `Set-Cookie: SP_AUTH` + `{ token, accountType, profileCompleted, account }` | `400 VALIDATION_ERROR` / `PASSWORD_MISMATCH`; `401 INVALID_OR_EXPIRED_OTP`; `403 FORBIDDEN_ACCOUNT_TYPE` *(rejects `ADMIN`)*; `409 EMAIL_ALREADY_EXISTS` / `IDENTITY_CARD_ALREADY_EXISTS`; `429 RATE_LIMIT_EXCEEDED` |
| `POST` | `/api/v1/auth/login` | `{ email, password }` | `200 OK` + `Set-Cookie: SP_AUTH` + `{ token, accountType, profileCompleted, account }` | `400 VALIDATION_ERROR` *(blank/invalid syntax)*; `401 INVALID_CREDENTIALS` *(wrong email or password mismatch; increments `failed_attempts`)*; `403 ACCOUNT_LOCKED` / `ACCOUNT_INACTIVE` / `ACCOUNT_SUSPENDED` / `ACCOUNT_DELETED`; `429 RATE_LIMIT_EXCEEDED` |
| `POST` | `/api/v1/auth/google` | `{ idToken, nonce }` | `200 OK` + `Set-Cookie: SP_AUTH` + `{ token, accountType, profileCompleted, account }` | `400 VALIDATION_ERROR`; `401 INVALID_GOOGLE_TOKEN` / `INVALID_OR_EXPIRED_NONCE`; `403 ACCOUNT_LOCKED` / `ACCOUNT_INACTIVE` / `ACCOUNT_SUSPENDED`; `429 RATE_LIMIT_EXCEEDED`; `503 GOOGLE_AUTH_UNCONFIGURED` |
| `GET` | `/api/v1/auth/me` | Authenticated (`SP_AUTH`) | `200 OK` `{ accountType, profileCompleted, account }` | `401 UNAUTHORIZED` / `SESSION_EXPIRED`; `403 ACCOUNT_LOCKED` / `ACCOUNT_INACTIVE` / `ACCOUNT_SUSPENDED` |
| `POST` | `/api/v1/auth/refresh` | Authenticated (`SP_AUTH`) | `200 OK` + rotated `Set-Cookie: SP_AUTH` + `{ token, accountType }` | `401 UNAUTHORIZED` / `SESSION_EXPIRED`; `403 ACCOUNT_INACTIVE` / `ACCOUNT_SUSPENDED` |
| `POST` | `/api/v1/auth/logout` | Optional `SP_AUTH` | `200 OK` + cleared `SP_AUTH` cookie `{ success: true }` | `200 OK` *(idempotent even if session already expired)* |
| `POST` | `/api/v1/auth/forgot-password` | `{ name, email }` | `200 OK` `{ success, message, email }` | `400 VALIDATION_ERROR`; `404 ACCOUNT_NOT_FOUND`; `429 RATE_LIMIT_EXCEEDED`; `503 MAIL_DELIVERY_FAILED` |
| `POST` | `/api/v1/auth/verify-otp` | `{ email, otp }` | `200 OK` `{ success, resetToken }` | `400 VALIDATION_ERROR`; `401 INVALID_OR_EXPIRED_OTP`; `429 RATE_LIMIT_EXCEEDED` |
| `POST` | `/api/v1/auth/reset-password` | `{ email, resetToken, newPassword, confirmPassword }` | `200 OK` `{ success, message }` | `400 VALIDATION_ERROR` / `PASSWORD_MISMATCH`; `401 INVALID_OR_EXPIRED_RESET_TOKEN`; `404 ACCOUNT_NOT_FOUND` |

### 7.2 Owner Mandatory Account Setup (`/api/v1/owner/**` — `ROLE_PARKING_OWNER`)

| Method | Endpoint | Description | Success Response | Error Status Codes & Error Keys |
| --- | --- | --- | --- | --- |
| `GET` | `/api/v1/owner/profile` | Fetch owner fields from `account`, `profileCompleted` flag, `missingFields[]`, and plot summary scoped to `AccountPrincipal.accountId()`. | `200 OK` `{ account, profileCompleted, missingFields, plotSummary }` | `401 UNAUTHORIZED`; `403 FORBIDDEN` *(non-owner account)* |
| `PUT` | `/api/v1/owner/profile` | Complete/update mandatory owner info (`name`, `phone`, `businessName`, `identityCard`, `address`; optional `supportEmail`, `description`) and set `profileCompleted = true`. | `200 OK` `{ success, profileCompleted: true, account }` | `400 VALIDATION_ERROR`; `401 UNAUTHORIZED`; `403 FORBIDDEN`; `409 IDENTITY_CARD_ALREADY_EXISTS` |

### 7.3 Owner Parking Plot Setup & Management (`/api/v1/owner/parking-plots/**` — `ROLE_PARKING_OWNER` + Profile Gate)

> [!WARNING]
> **Mandatory Profile Gate**: `POST`, `PUT`, `POST .../photos`, and `PATCH .../status` (when publishing) check `account.isProfileCompleted() == true`. If false, return:
> `HTTP 403`: `{ "success": false, "error": "OWNER_PROFILE_INCOMPLETE", "message": "Please complete your owner account information before setting up a parking plot." }`

| Method | Endpoint | Description & Rules | Success Response | Error Status Codes & Error Keys |
| --- | --- | --- | --- | --- |
| `GET` | `/api/v1/owner/parking-plots` | List non-archived plots owned by current `PARKING_OWNER` (`?status=`; includes `DRAFT`, `PUBLISHED`, `PAUSED`, `SUSPENDED`). | `200 OK` `{ plots, total }` | `400 INVALID_QUERY_PARAMS`; `401 UNAUTHORIZED`; `403 FORBIDDEN` |
| `GET` | `/api/v1/owner/parking-plots/{plotId}` | Fetch single owned plot for editing (`plot.ownerAccountId == principal.accountId()`). | `200 OK` `{ plot }` | `400 INVALID_ID`; `401 UNAUTHORIZED`; `403 FORBIDDEN`; `404 PLOT_NOT_FOUND` |
| `POST` | `/api/v1/owner/parking-plots` | Register a new parking plot (defaults to `PUBLISHED` unless `saveAsDraft = true`). Requires >= 1 active `vehicleFee` when publishing. | `201 Created` `{ success, plot }` | `400 VALIDATION_ERROR` / `PLOT_MISSING_VEHICLE_FEES` / `INVALID_VEHICLE_TYPE`; `401 UNAUTHORIZED`; `403 OWNER_PROFILE_INCOMPLETE` / `FORBIDDEN`; `409 DUPLICATE_VEHICLE_TYPE_IN_PLOT` |
| `PUT` | `/api/v1/owner/parking-plots/{plotId}` | Update plot address, coordinates, allowed vehicles, fees, amenities, and customer notes atomically. | `200 OK` `{ success, plot }` | `400 VALIDATION_ERROR` / `PLOT_MISSING_VEHICLE_FEES` / `INVALID_VEHICLE_TYPE`; `401 UNAUTHORIZED`; `403 OWNER_PROFILE_INCOMPLETE` / `PLOT_SUSPENDED_BY_ADMIN` / `FORBIDDEN`; `404 PLOT_NOT_FOUND`; `409 DUPLICATE_VEHICLE_TYPE_IN_PLOT` / `PLOT_ARCHIVED_TERMINAL` |
| `PATCH` | `/api/v1/owner/parking-plots/{plotId}/status` | Switch between `PUBLISHED`, `PAUSED`, `DRAFT` following Section 4.2 transition preconditions. | `200 OK` `{ success, plotId, status }` | `400 VALIDATION_ERROR` / `PLOT_MISSING_VEHICLE_FEES`; `401 UNAUTHORIZED`; `403 OWNER_PROFILE_INCOMPLETE` / `PLOT_SUSPENDED_BY_ADMIN` / `FORBIDDEN`; `404 PLOT_NOT_FOUND`; `409 INVALID_STATE_TRANSITION` / `PLOT_ARCHIVED_TERMINAL` |
| `DELETE` | `/api/v1/owner/parking-plots/{plotId}` | Archive plot (`status = 'ARCHIVED'`); immediately removes plot from `/map`. | `200 OK` `{ success, plotId, status: "ARCHIVED" }` | `400 INVALID_ID`; `401 UNAUTHORIZED`; `403 PLOT_SUSPENDED_BY_ADMIN` / `FORBIDDEN`; `404 PLOT_NOT_FOUND`; `409 PLOT_ARCHIVED_TERMINAL` |
| `POST` | `/api/v1/owner/parking-plots/{plotId}/photos` | Upload plot photos (multipart; max photos `PARKING_IMAGE_MAX_COUNT` [default `5`], allowed extensions `PARKING_IMAGE_ALLOWED_TYPES` [default `.jpg,.jpeg,.png,.webp`], max size `PARKING_IMAGE_MAX_SIZE_MB` [default `5 MB`]) to [storage/parking_image](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/storage/parking_image)`/{plotId}/{uuid}.{ext}`. | `201 Created` `{ success, photos }` | `400 VALIDATION_ERROR` / `MAX_PHOTOS_EXCEEDED`; `401 UNAUTHORIZED`; `403 OWNER_PROFILE_INCOMPLETE` / `FORBIDDEN`; `404 PLOT_NOT_FOUND`; `413 FILE_TOO_LARGE`; `415 UNSUPPORTED_IMAGE_TYPE` |
| `DELETE` | `/api/v1/owner/parking-plots/{plotId}/photos/{photoId}` | Delete a plot photo (removes DB row and file from `storage/parking_image/{plotId}/`). | `200 OK` `{ success }` | `400 INVALID_ID`; `401 UNAUTHORIZED`; `403 FORBIDDEN`; `404 PLOT_NOT_FOUND` / `PHOTO_NOT_FOUND` |

#### Example `POST /api/v1/owner/parking-plots` Payload

```json
{
  "name": "Saigon Hi-Tech Safe Parking",
  "addressLine": "120 D1 Street, High-Tech Park",
  "wardDistrict": "Tang Nhon Phu, Thu Duc City",
  "city": "Ho Chi Minh City",
  "latitude": 10.841250,
  "longitude": 106.809920,
  "totalCapacity": 120,
  "isOpen24h": false,
  "operatingHours": "06:00 - 23:00 Daily",
  "contactPhone": "0901234567",
  "additionalInfo": "Entrance via Gate B next to the pharmacy. 2.2m basement height limit. Free helmet storage at security booth. Accepts cash and VietQR.",
  "amenities": ["COVERED", "CCTV", "SECURITY_24_7", "CASHLESS_PAYMENT"],
  "saveAsDraft": false,
  "vehicleFees": [
    {
      "vehicleTypeId": 1,
      "capacity": 80,
      "pricingModel": "FLAT_PER_ENTRY",
      "baseFee": 5000,
      "overnightFee": 15000,
      "monthlyFee": 120000,
      "feeNote": "Flat 5,000 VND per daytime entry"
    },
    {
      "vehicleTypeId": 3,
      "capacity": 40,
      "pricingModel": "HOURLY",
      "baseFee": 20000,
      "extraHourFee": 15000,
      "dailyMaxFee": 150000,
      "monthlyFee": 1500000,
      "feeNote": "First hour 20,000 VND; 15,000 VND each additional hour"
    }
  ]
}
```

### 7.4 Map Discovery & Fee Calculator APIs (Public Read-Only Map + Authenticated Geocoding)

> [!NOTE]
> Read-only map listing, detail, vehicle-type filter, and backend fee calculation APIs under `/api/v1/public/**` allow unauthenticated visitors to view `/map` and estimate parking session costs. Geocoding endpoints remain under the authenticated chain (`SP_AUTH`) for owner plot setup and signed-in navigation.

| Method | Endpoint | Access | Description & Parameters | Success Response | Error Status Codes & Error Keys |
| --- | --- | --- | --- | --- | --- |
| `GET` | `/api/v1/public/vehicle-types` | Public (read-only) | Fetch active vehicle types for map filters & owner wizard. | `200 OK` `{ vehicleTypes }` | `500` *(unexpected server error only)* |
| `GET` | `/api/v1/public/parking-plots` | Public (read-only) | Query published plots (`q`, `city`, `vehicleTypeId`, `maxBaseFee`, `open24h`, `amenities`, `minLat`, `maxLat`, `minLng`, `maxLng`, `page`, `size`). | `200 OK` `{ content, page, size, totalElements }` | `400 INVALID_QUERY_PARAMS` *(e.g. `minLat > maxLat`, `maxBaseFee < 0`, invalid `amenities`)* |
| `GET` | `/api/v1/public/parking-plots/{plotId}` | Public (read-only) | Fetch full details for a selected `PUBLISHED` map pin (`photos` from `/storage/parking_image/**`, `vehicleFees`, `amenities`, `additionalInfo`). | `200 OK` `{ plot }` | `400 INVALID_ID`; `404 PLOT_NOT_FOUND` *(also returned for non-`PUBLISHED` plots)* |
| `POST` | `/api/v1/public/parking-plots/{plotId}/calculate-fee` | Public (read-only) | Invoke backend `ParkingFeeCalculatorEngine` for `{ vehicleTypeId, checkInTime, checkOutTime }` (or `durationMinutes`) against the plot's active `parking_plot_vehicle_fee` rule. | `200 OK` `{ plotId, vehicleTypeId, pricingModel, currency, durationMinutes, billableHours, billableDays, overnightNights, dailyCapSavings, totalFee, breakdown, monthlyFee, monthlyPassRecommended }` | `400 VALIDATION_ERROR` / `INVALID_ID`; `404 PLOT_NOT_FOUND` / `VEHICLE_FEE_NOT_FOUND` |
| `GET` | `/api/v1/geocode` | `CUSTOMER` / `PARKING_OWNER` / `ADMIN` | Forward geocode an address query (`q`, Redis cached 24h). | `200 OK` `{ results }` *(top 5 matches)* | `400 VALIDATION_ERROR`; `401 UNAUTHORIZED`; `429 RATE_LIMIT_EXCEEDED`; `503 GEOCODER_UNAVAILABLE` |
| `GET` | `/api/v1/geocode/reverse` | `CUSTOMER` / `PARKING_OWNER` / `ADMIN` | Reverse geocode map coordinates (`lat`, `lng`). | `200 OK` `{ suggestion }` | `400 VALIDATION_ERROR`; `401 UNAUTHORIZED`; `429 RATE_LIMIT_EXCEEDED`; `503 GEOCODER_UNAVAILABLE` |

#### Example `POST /api/v1/public/parking-plots/{plotId}/calculate-fee` Request & Response

```json
// Request
{
  "vehicleTypeId": 3,
  "checkInTime": "2026-11-27T08:30:00",
  "checkOutTime": "2026-11-27T12:15:00"
}

// 200 OK Response
{
  "success": true,
  "plotId": 12,
  "vehicleTypeId": 3,
  "vehicleTypeName": "4-Seat Car / Sedan",
  "pricingModel": "HOURLY",
  "currency": "VND",
  "durationMinutes": 225,
  "billableHours": 4,
  "billableDays": 1,
  "overnightNights": 0,
  "dailyCapSavings": 0,
  "totalFee": 65000,
  "monthlyFee": 1500000,
  "monthlyPassRecommended": false,
  "breakdown": [
    { "label": "First hour (base fee)", "quantity": 1, "unitFee": 20000, "amount": 20000 },
    { "label": "Additional hours", "quantity": 3, "unitFee": 15000, "amount": 45000 }
  ]
}
```

### 7.5 Account Profile Picture & Customer Service APIs (`/api/v1/me/**` & `/api/v1/customer/**`)

| Method | Endpoint | Access | Description & Rules | Success Response | Error Status Codes & Error Keys |
| --- | --- | --- | --- | --- | --- |
| `POST` | `/api/v1/me/profile/picture` | `CUSTOMER` / `PARKING_OWNER` / `ADMIN` | Upload/replace profile avatar (multipart; allowed extensions `PROFILE_IMAGE_ALLOWED_TYPES` [default `.jpg,.jpeg,.png,.webp`], max size `PROFILE_IMAGE_MAX_SIZE_MB` [default `5 MB`]) to [storage/profile_image](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/storage/profile_image)`/{accountId}_{uuid}.{ext}`; updates `account.profile_picture` and deletes previous file. | `200 OK` `{ success, profilePicture }` | `400 VALIDATION_ERROR`; `401 UNAUTHORIZED`; `413 FILE_TOO_LARGE`; `415 UNSUPPORTED_IMAGE_TYPE` |
| `GET` / `PUT` | `/api/v1/customer/profile` | `ROLE_CUSTOMER` | View and update signed-in customer profile (`name`, `phone`, `identityCard`, `address`) scoped to `AccountPrincipal.accountId()`. | `200 OK` `{ account }` | `400 VALIDATION_ERROR`; `401 UNAUTHORIZED`; `403 FORBIDDEN`; `409 IDENTITY_CARD_ALREADY_EXISTS` |
| `POST` | `/api/v1/customer/feedback` | `ROLE_CUSTOMER` | Submit feedback with optional attachments (`support_case.account_id = principal.accountId()`). | `201 Created` `{ success, feedbackId }` | `400 VALIDATION_ERROR` / `MAX_ATTACHMENTS_EXCEEDED`; `401 UNAUTHORIZED`; `403 FORBIDDEN`; `413 FILE_TOO_LARGE`; `415 UNSUPPORTED_MEDIA_TYPE` |
| `GET` | `/api/v1/customer/feedback` | `ROLE_CUSTOMER` | List feedback submitted by the signed-in customer (`principal.accountId()`). | `200 OK` `[ ... ]` | `401 UNAUTHORIZED`; `403 FORBIDDEN` |

### 7.6 Admin Management, Moderation & System Config APIs (`/api/v1/admin/**` & `/api/v1/system-config` — `ROLE_ADMIN` Only)

| Method | Endpoint | Description | Success Response | Error Status Codes & Error Keys |
| --- | --- | --- | --- | --- |
| `GET` / `POST` / `PUT` / `PATCH` | `/api/v1/admin/accounts` | Unified account directory (`?accountType=&status=&q=`), create `ADMIN`/`PARKING_OWNER`, update, lock/unlock/deactivate accounts (revoking Redis sessions). | `200 OK` / `201 Created` `{ accounts / account }` | `400 VALIDATION_ERROR`; `401 UNAUTHORIZED`; `403 FORBIDDEN` *(including protected super-admin / self-lock)*; `404 ACCOUNT_NOT_FOUND`; `409 EMAIL_ALREADY_EXISTS` / `IDENTITY_CARD_ALREADY_EXISTS` |
| `GET` | `/api/v1/admin/parking-plots` | Paginated oversight list of all parking plots & owners (`status`, `city`, `ownerAccountId`, `q`). | `200 OK` `{ content, page, size, totalElements }` | `400 INVALID_QUERY_PARAMS`; `401 UNAUTHORIZED`; `403 FORBIDDEN` |
| `PATCH` | `/api/v1/admin/parking-plots/{plotId}/moderate` | `SUSPEND` or `RESTORE` (`SUSPENDED -> PUBLISHED`) a plot. **Both `SUSPEND` and `RESTORE` require a non-empty `moderationNote` (max 1000 chars)**; writes `audit_log` (`account_id`) and sends `system_notification` to `plot.ownerAccountId`. | `200 OK` `{ success, plot }` | `400 MODERATION_NOTE_REQUIRED` / `VALIDATION_ERROR` / `PLOT_CANNOT_RESTORE`; `401 UNAUTHORIZED`; `403 FORBIDDEN`; `404 PLOT_NOT_FOUND`; `409 INVALID_STATE_TRANSITION` / `PLOT_ARCHIVED_TERMINAL` |
| `GET` / `PUT` | `/api/v1/system-config` | Read and update platform configuration keys, including `PARKING_IMAGE_MAX_SIZE_MB`, `PROFILE_IMAGE_MAX_SIZE_MB`, `PARKING_IMAGE_ALLOWED_TYPES`, `PROFILE_IMAGE_ALLOWED_TYPES`, and `PARKING_IMAGE_MAX_COUNT` (writes `audit_log` and invalidates config cache). | `200 OK` `{ ...configMap }` / `{ success: true }` | `400 VALIDATION_ERROR`; `401 UNAUTHORIZED`; `403 FORBIDDEN` |

### 7.7 Field-by-Field Input Validation Specification

All inputs are validated at both the **React form layer** (immediate inline feedback) and **Spring Bean Validation / Service layer** (authoritative enforcement returning `400 VALIDATION_ERROR` with `fieldErrors` unless noted otherwise).

#### 7.7.1 Auth, Registration & Password Recovery Inputs

| Field | Type | Required | Validation Rules (Length / Format / Range) | Normalization | Failure Code |
| --- | --- | :---: | --- | --- | --- |
| `name` | `String` | Yes *(register / forgot-pw)* | `2–100` chars; **English or Vietnamese letters only** matching `InputPatterns.ENGLISH_VIETNAMESE_NAME_REGEX` (ASCII `A-Za-z` + Vietnamese diacritic letters, with single spaces, `'`, `.`, or `-` separators; rejects digits, emojis, and other scripts) | `trim()`, collapse multi-spaces | `400 VALIDATION_ERROR` |
| `email` | `String` | Yes | `5–100` chars; matches `InputPatterns.EMAIL_REGEX` (`^[^\s@]+@[^\s@]+\.[^\s@]+$`) and `isValidLoginInput` (no `'`, `"`, `;`, `--`) | `trim().toLowerCase()` | `400 VALIDATION_ERROR` / `409 EMAIL_ALREADY_EXISTS` |
| `password` | `String` | Yes | `6–64` chars, non-blank (must contain non-whitespace; UI encourages >= 8 chars with letter + number on signup/reset; login also verified via `isValidLoginInput`) | Not trimmed on comparison | `400 VALIDATION_ERROR` / `401 INVALID_CREDENTIALS` |
| `confirmPassword` | `String` | Yes *(signup / reset / change-pw)* | Non-blank; must match `password` / `newPassword` character-for-character | Exact comparison | `400 PASSWORD_MISMATCH` |
| `accountType` | `String` | Yes *(/register*)* | Self-registration allows only `CUSTOMER` or `PARKING_OWNER` (`ADMIN` endpoints additionally allow `ADMIN`) | `trim().toUpperCase()` | `400 VALIDATION_ERROR` / `403 FORBIDDEN_ACCOUNT_TYPE` |
| `otp` | `String` | Yes *(/register & /verify-otp)* | Exact 6 ASCII digits (`^[0-9]{6}$`) | `trim()` | `400 VALIDATION_ERROR` / `401 INVALID_OR_EXPIRED_OTP` |
| `resetToken` | `String` | Yes *(/reset-password)* | 32-character hex token (`^[a-fA-F0-9]{32}$`) | `trim()` | `400 VALIDATION_ERROR` / `401 INVALID_OR_EXPIRED_RESET_TOKEN` |
| `idToken`, `nonce` | `String` | Yes *(/google)* | Non-blank Google ID token; `nonce` 32-char hex string matching Redis store | `trim()` | `400 VALIDATION_ERROR` / `401 INVALID_GOOGLE_TOKEN` |

#### 7.7.2 Owner Mandatory Setup, Customer Profile & Avatar Inputs

| Field | Type | Required | Validation Rules (Length / Format / Range) | Normalization | Failure Code |
| --- | --- | :---: | --- | --- | --- |
| `name` | `String` | Yes | `2–100` chars; **English or Vietnamese letters only** matching `InputPatterns.ENGLISH_VIETNAMESE_NAME_REGEX` | `trim()`, collapse multi-spaces | `400 VALIDATION_ERROR` |
| `phone` | `String` | Yes *(Owner)* / Opt *(Customer)* | `8–20` chars; stripped spaces/hyphens must match `^(0|\+84)[0-9]{8,14}$` or international `^\+?[0-9]{8,15}$` | Strip spaces/dots/hyphens | `400 VALIDATION_ERROR` |
| `businessName` | `String` | Yes *(Owner)* | `2–150` chars; English or Vietnamese printable business name text | `trim()` | `400 VALIDATION_ERROR` |
| `identityCard` | `String` | Yes *(Owner)* / Opt *(Customer)* | `9–30` chars; alphanumeric (`^[A-Za-z0-9]{9,30}$`, covering 9/12-digit CCCD/CMND & passports); unique across `account` | `trim().toUpperCase()` | `400 VALIDATION_ERROR` / `409 IDENTITY_CARD_ALREADY_EXISTS` |
| `address` | `String` | Yes *(Owner)* / Opt *(Customer)* | `5–255` chars; non-blank street/area address | `trim()` | `400 VALIDATION_ERROR` |
| `supportEmail` | `String` | Optional *(Owner)* | If non-blank, `<= 100` chars and matches `InputPatterns.EMAIL_REGEX` | `trim().toLowerCase()` | `400 VALIDATION_ERROR` |
| `description` | `String` | Optional | `<= 500` chars plain text | `trim()` | `400 VALIDATION_ERROR` |
| `file` *(profile avatar)* | `MultipartFile` | Yes | Non-empty; file extension in `system_config.PROFILE_IMAGE_ALLOWED_TYPES` (default `.jpg,.jpeg,.png,.webp`) with matching MIME/magic bytes; size `1 B .. PROFILE_IMAGE_MAX_SIZE_MB` (default `5 MB`); stored in [storage/profile_image](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/storage/profile_image) | UUID filename `{accountId}_{uuid}.{ext}` | `400 VALIDATION_ERROR` / `413 FILE_TOO_LARGE` / `415 UNSUPPORTED_IMAGE_TYPE` |

#### 7.7.3 Parking Plot Setup & Photo Upload Inputs (`POST` / `PUT /api/v1/owner/parking-plots`)

| Field | Type | Required | Validation Rules (Length / Format / Range) | Normalization | Failure Code |
| --- | --- | :---: | --- | --- | --- |
| `name` | `String` | Yes | `3–150` chars; English or Vietnamese letters, digits, spaces, and standard punctuation (`- ' . / & , ( )`) | `trim()` | `400 VALIDATION_ERROR` |
| `addressLine` | `String` | Yes | `5–255` chars; non-blank | `trim()` | `400 VALIDATION_ERROR` |
| `wardDistrict` | `String` | Optional | `<= 120` chars | `trim()` | `400 VALIDATION_ERROR` |
| `city` | `String` | Yes | `2–80` chars; non-blank | `trim()` | `400 VALIDATION_ERROR` |
| `latitude` | `BigDecimal` | Yes | Range `[-90.000000, 90.000000]` | Rounded to 6 decimal places | `400 VALIDATION_ERROR` |
| `longitude` | `BigDecimal` | Yes | Range `[-180.000000, 180.000000]` | Rounded to 6 decimal places | `400 VALIDATION_ERROR` |
| `totalCapacity` | `Integer` | Optional | If present, integer `1..100000` | — | `400 VALIDATION_ERROR` |
| `isOpen24h` | `Boolean` | Yes | Boolean (defaults to `false`) | — | `400 VALIDATION_ERROR` |
| `operatingHours` | `String` | Conditional | **Required** when `isOpen24h = false` (`3–120` chars); optional when `isOpen24h = true` | `trim()` | `400 VALIDATION_ERROR` |
| `contactPhone` | `String` | Optional | Defaults to owner `account.phone` when blank; if supplied, matches phone regex (`8–20` chars) | Strip spaces/hyphens | `400 VALIDATION_ERROR` |
| `additionalInfo` | `String` | Optional | `<= 2000` chars plain text (escaped on render; zero raw HTML) | `trim()` | `400 VALIDATION_ERROR` |
| `amenities` | `List<String>` | Optional | Each code must belong to `{'COVERED','CCTV','SECURITY_24_7','EV_CHARGING','LIGHTING','WHEELCHAIR_ACCESS','CAR_WASH','CASHLESS_PAYMENT'}` | Uppercased & deduplicated | `400 VALIDATION_ERROR` |
| `saveAsDraft` | `Boolean` | Optional | Defaults to `false`; when `false`, `vehicleFees` must have `>= 1` active entry | — | `400 PLOT_MISSING_VEHICLE_FEES` |
| `photos` | `MultipartFile[]` | Yes *(upload)* | `1..PARKING_IMAGE_MAX_COUNT` files/request, total active photos/plot `<= PARKING_IMAGE_MAX_COUNT` (default `5`); file extension in `PARKING_IMAGE_ALLOWED_TYPES` (default `.jpg,.jpeg,.png,.webp`) with matching MIME/magic bytes; each `<= PARKING_IMAGE_MAX_SIZE_MB` (default `5 MB`); saved to [storage/parking_image](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/storage/parking_image) | UUID filename `{plotId}/{uuid}.{ext}` | `400 MAX_PHOTOS_EXCEEDED` / `413 FILE_TOO_LARGE` / `415 UNSUPPORTED_IMAGE_TYPE` |

#### 7.7.4 Vehicle Fee Schedule Inputs (`vehicleFees[]`)

| Field | Type | Required | Validation Rules (Length / Format / Range) | Normalization | Failure Code |
| --- | --- | :---: | --- | --- | --- |
| `vehicleTypeId` | `Short` | Yes | Positive ID existing in `vehicle_type` with `is_active = TRUE`; no duplicates within the same plot | — | `400 INVALID_VEHICLE_TYPE` / `409 DUPLICATE_VEHICLE_TYPE_IN_PLOT` |
| `capacity` | `Integer` | Optional | If present, `>= 1` (and `<= totalCapacity` when `totalCapacity` is set) | — | `400 VALIDATION_ERROR` |
| `pricingModel` | `String` | Yes | Enum `HOURLY`, `FLAT_PER_ENTRY`, `DAILY`, `FREE` | `trim().toUpperCase()` | `400 VALIDATION_ERROR` |
| `baseFee` | `BigDecimal` | Yes | Integer amount `0..999,999,999,999` (`NUMERIC(12,0)`); **must equal `0` when `pricingModel = 'FREE'`** and **`> 0` when `pricingModel != 'FREE'`** | Whole integer currency units | `400 VALIDATION_ERROR` |
| `extraHourFee` | `BigDecimal` | Optional | If present, `>= 0` (must be `NULL` or `0` when `pricingModel = 'FREE'`) | Whole integer currency units | `400 VALIDATION_ERROR` |
| `dailyMaxFee` | `BigDecimal` | Optional | If present, `>= 0` and `>= baseFee` when `pricingModel = 'HOURLY'` | Whole integer currency units | `400 VALIDATION_ERROR` |
| `overnightFee`, `monthlyFee` | `BigDecimal` | Optional | If present, `>= 0` (`<= 999,999,999,999`) | Whole integer currency units | `400 VALIDATION_ERROR` |
| `currency` | `String` | Optional | Defaults to `'VND'`; allowed `'VND'` (`<= 10` chars) | `trim().toUpperCase()` | `400 VALIDATION_ERROR` |
| `feeNote` | `String` | Optional | `<= 255` chars plain text | `trim()` | `400 VALIDATION_ERROR` |
| `isActive` | `Boolean` | Optional | Defaults to `true`; at least 1 active entry required when publishing (`saveAsDraft = false`) | — | `400 PLOT_MISSING_VEHICLE_FEES` |

#### 7.7.5 Map Query, Fee Calculation, Geocoding, Feedback, Status Patch, Moderation & System Config Inputs

| Endpoint / Operation | Field | Required | Validation Rules | Failure Code |
| --- | --- | :---: | --- | --- |
| `GET /api/v1/public/parking-plots` | `q`, `city`, `vehicleTypeId`, `maxBaseFee`, `minLat`/`maxLat`, `minLng`/`maxLng`, `amenities`, `page`, `size` | Opt | `q <= 120` chars, `city <= 80` chars, `vehicleTypeId > 0`, `maxBaseFee >= 0`, `lat ∈ [-90,90]` (`minLat <= maxLat`), `lng ∈ [-180,180]` (`minLng <= maxLng`), valid `amenities` CSV, `page >= 0`, `size ∈ [1,100]` | `400 INVALID_QUERY_PARAMS` |
| `POST .../public/parking-plots/{plotId}/calculate-fee` | `vehicleTypeId`, (`checkInTime` + `checkOutTime` OR `durationMinutes`) | `vehicleTypeId` + window | `vehicleTypeId > 0` active on plot; ISO-8601 `checkOutTime > checkInTime` (`1 min .. 365 days`) OR `durationMinutes ∈ [1, 525600]` | `400 VALIDATION_ERROR` / `404 PLOT_NOT_FOUND` / `404 VEHICLE_FEE_NOT_FOUND` |
| `GET /api/v1/geocode`, `/reverse` | `q` / (`lat`, `lng`) | Yes | `q`: `3–200` chars; `lat ∈ [-90,90]`; `lng ∈ [-180,180]` | `400 VALIDATION_ERROR` |
| `PATCH .../parking-plots/{plotId}/status` | `status` | Yes | Enum `DRAFT`, `PUBLISHED`, `PAUSED`; transition must satisfy Section 4.2 table | `400 VALIDATION_ERROR` / `409 INVALID_STATE_TRANSITION` |
| `POST /api/v1/customer/feedback` | `feedbackType`, `content`, `attachments` | `type`, `content` | `feedbackType` in allowed categories (`<= 40` chars); `content`: `10–2000` chars; `attachments` within `system_config` count & MB limits (`image/*` or `video/*`) | `400 VALIDATION_ERROR` / `413` / `415` |
| `PATCH .../admin/parking-plots/{plotId}/moderate` | `action`, `moderationNote` | `action`, `moderationNote` | `action` in `{'SUSPEND','RESTORE'}`; `moderationNote` **required on both `SUSPEND` (`5–1000` chars) and `RESTORE` (`SUSPENDED -> PUBLISHED`, `1–1000` chars, non-blank)** | `400 MODERATION_NOTE_REQUIRED` / `400 VALIDATION_ERROR` / `409 INVALID_STATE_TRANSITION` |
| `PUT /api/v1/system-config` | `key`, `value` | Yes | `PARKING_IMAGE_MAX_SIZE_MB` & `PROFILE_IMAGE_MAX_SIZE_MB`: integer `1..50`; `PARKING_IMAGE_MAX_COUNT`: integer `1..20`; `PARKING_IMAGE_ALLOWED_TYPES` & `PROFILE_IMAGE_ALLOWED_TYPES`: comma-separated lowercase extensions starting with `.` (e.g. `.png,.jpg,.jpeg,.webp`), safe raster image formats only, `<= 255` chars | `400 VALIDATION_ERROR` |

---

## 8. Frontend Architecture & Refactoring Plan (React 19 + TypeScript + Leaflet)

### 8.1 Dependencies

Add to [frontend/package.json](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/frontend/package.json):
- `leaflet` (`^1.9.4`)
- `@types/leaflet` (`^1.9.x`, devDependency)
- `leaflet.markercluster` + `@types/leaflet.markercluster` (optional Phase 4 clustering enhancement)

### 8.2 Existing Frontend Files to Refactor (Unified Account & No Guest Mode)

| File | Required Changes |
| --- | --- |
| [useAuth.ts](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/frontend/src/hooks/useAuth.ts) & [useCustomerAuth.ts](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/frontend/src/hooks/useCustomerAuth.ts) | Consolidate both hooks into unified [useAuth.ts](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/frontend/src/hooks/useAuth.ts) with `AccountType = 'customer' \| 'parking_owner' \| 'admin'`, single `sp_session` state, `profileCompleted` flag, and `setOwnerProfileCompleted(boolean)`. Deprecate/remove `useCustomerAuth.ts`. |
| [ProtectedRoute.tsx](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/frontend/src/components/ProtectedRoute.tsx) & [PublicOnlyRoute.tsx](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/frontend/src/components/PublicOnlyRoute.tsx) | Update to `AccountType`; redirect unauthenticated visitors on protected routes (`/customer/*`, `/owner/*`, `/admin/*`) to `/login?next={pathname+search}`; route signed-in users away from auth pages (`customer` -> `next` or `/map`, `parking_owner` -> `/owner/setup-account` or `/owner/dashboard`, `admin` -> `/admin/dashboard`). |
| [NavBar.tsx](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/frontend/src/components/NavBar.tsx) & [NavBar.module.css](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/frontend/src/components/NavBar.module.css) | **Remove Guest badge & popover** (`.guestBadgeBtn`, `.popoverAvatarGuest`, "Guest Driver" indicator). When unauthenticated, show **Find Parking Map** (`/map`), **Sign In** (`/login`), and **Create Account** (`/register`). When authenticated, render role-specific links: `CUSTOMER` (`Find Parking Map`, `Customer Dashboard`, `Feedback`), `PARKING_OWNER` (`Owner Dashboard`, `Add Parking Plot`, `Parking Map`, `Account Setup`), `ADMIN` (`Admin Console`, `Parking Map`). |
| [LoginPage.tsx](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/frontend/src/pages/auth/LoginPage.tsx), [CustomerLoginPage.tsx](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/frontend/src/pages/customer/CustomerLoginPage.tsx), [RegisterPage.tsx](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/frontend/src/pages/auth/RegisterPage.tsx), [CustomerRegisterPage.tsx](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/frontend/src/pages/customer/CustomerRegisterPage.tsx) | Unify `/login` across all 3 account types (support email/password + Google OAuth and honor `?next=` redirect back to `/map?plotId=...`; redirect `/customer/login` -> `/login`). Unify `/register` with an explicit **Account Type Selector** (**"Customer — Find & Use Parking"** vs **"Parking Owner — List & Manage Plots"**) + OTP verification; keep `/customer/register` and `/owner/register` as pre-selected routes. |
| [FeedbackPage.tsx](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/frontend/src/pages/customer/FeedbackPage.tsx) & [CustomerEntryPage.tsx](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/frontend/src/pages/customer/CustomerEntryPage.tsx) | Remove anonymous/guest submission fallback (`customerName` / `email` manual guest entry and `publicFeedback` call); wrap `/customer/feedback` in `ProtectedRoute(['customer'])` and post solely to `POST /api/v1/customer/feedback`. Retire anonymous `/customer/entry` portal (redirect to `/customer/dashboard` or `/login`). |
| [App.tsx](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/frontend/src/App.tsx) | Keep `/map` publicly viewable (read-only); gate `/customer/dashboard` & `/customer/feedback` behind `ProtectedRoute(['customer'])`; gate `/owner/*` behind `ProtectedRoute(['parking_owner'])` + `OwnerProfileGuard`; gate all `/admin/*` and `/staff/blacklist` behind `ProtectedRoute(['admin'])`; redirect legacy `/staff/dashboard` -> `/admin/dashboard`. |
| [adminShared.tsx](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/frontend/src/pages/admin/adminShared.tsx), [StaffManagementPage.tsx](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/frontend/src/pages/admin/StaffManagementPage.tsx), [CustomerManagementPage.tsx](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/frontend/src/pages/admin/CustomerManagementPage.tsx), [SystemConfigPage.tsx](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/frontend/src/pages/admin/SystemConfigPage.tsx), [BlacklistPage.tsx](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/frontend/src/pages/staff/BlacklistPage.tsx), [ProfilePage.tsx](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/frontend/src/pages/admin/ProfilePage.tsx), [AccountPasswordResetPage.tsx](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/frontend/src/pages/admin/AccountPasswordResetPage.tsx) | Consolidate `adminShared.tsx` navigation for `admin`; upgrade Account Management (`/admin/accounts` / `/admin/staff-management`) to display unified `account` rows (`CUSTOMER`, `PARKING_OWNER` with profile-complete badge, `ADMIN`) using `accountId`; wire profile picture upload to `POST /api/v1/me/profile/picture` (`/storage/profile_image/**`); update `SystemConfigPage.tsx` with controls for `PARKING_IMAGE_MAX_SIZE_MB`, `PROFILE_IMAGE_MAX_SIZE_MB`, `PARKING_IMAGE_ALLOWED_TYPES` & `PROFILE_IMAGE_ALLOWED_TYPES` (admin extension input e.g. `.png, .jpg, .webp`), and `PARKING_IMAGE_MAX_COUNT`; remove remaining `manager`/`staff`/`attendant` checks. |
| [HomePage.tsx](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/frontend/src/pages/public/HomePage.tsx), [endpoints.ts](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/frontend/src/api/endpoints.ts), [vite.config.ts](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/frontend/vite.config.ts) | Link HomePage CTAs directly to **"Explore Parking Map"** (`/map`), **"Create Customer Account"** (`/register?type=customer`), and **"List Your Parking"** (`/owner/register`). Update `endpoints.ts` with `public.parkingPlots.*` (including `calculateFee`), `public.vehicleTypes`, `public.config`, `geocode`, `me.profilePicture`, `auth.*`, `owner.*`, and `admin.*`. Add `/storage` dev proxy rule to `http://localhost:8080` in `vite.config.ts` so `/storage/profile_image/**` and `/storage/parking_image/**` render cleanly in Vite dev mode. |

### 8.3 New & Updated Route Blueprint

| Route | Component | Guard | Purpose |
| --- | --- | --- | --- |
| `/` | `HomePage` | Public | Informational showcase + Explore Map, Create Customer Account & List Parking CTAs. |
| `/login`, `/register`, `/owner/register`, `/customer/register` | Unified `LoginPage` / `RegisterPage` | `PublicOnlyRoute` | Unified sign-in and account creation (`CUSTOMER` or `PARKING_OWNER` with 6-digit OTP). |
| `/map` (alias `/parking-map`) | `ParkingMapPage` | **Public** *(read-only browsing; **"Go to location"** requires sign-in)* | Publicly viewable interactive Leaflet map + search/filters + plot list + detail drawer with fees, backend fee calculator estimator, owner notes & **"Go to location"** Google Maps redirect for signed-in users. |
| `/customer/dashboard`, `/customer/feedback` | `CustomerDashboardPage`, `FeedbackPage` | `ProtectedRoute(['customer'])` | Customer profile, avatar upload (`storage/profile_image`), feedback submission & history (no guest submission). |
| `/owner/setup-account` | `OwnerAccountSetupPage` | `ProtectedRoute(['parking_owner'])` | Mandatory owner account info form (`account` fields) before parking plot setup. |
| `/owner/dashboard` | `OwnerDashboardPage` | `ProtectedRoute(['parking_owner'])` + `OwnerProfileGuard` | Owner workspace: KPI cards, plot list, Publish/Pause/Edit/Archive actions, "View on Map" (`/map?plotId={id}`). |
| `/owner/plots/new`, `/owner/plots/:plotId/edit` | `ParkingPlotFormPage` | `ProtectedRoute(['parking_owner'])` + `OwnerProfileGuard` | 4-step wizard (`StepProgress.tsx`): Address + Pin Picker -> Allowed Vehicles & Fees -> Hours, Amenities, Notes & Photos (`storage/parking_image`) -> Map Preview & Publish. |
| `/admin/accounts`, `/admin/parking-plots` | `AccountManagementPage`, `ParkingPlotModerationPage` | `ProtectedRoute(['admin'])` | Admin oversight for all `account` types and parking plot moderation inside `AdminLayout`. |

```text
frontend/src/
├── types/
│   └── parkingPlot.ts                              # Account, AccountType, VehicleType, VehicleFee, ParkingPlot, FeeCalculation, MapFilters
├── hooks/
│   └── useAuth.ts                                  # Consolidated single-session hook (customer | parking_owner | admin)
├── components/
│   ├── OwnerProfileGuard.tsx                       # Checks /api/v1/owner/profile & session; redirects incomplete owners -> /owner/setup-account
│   └── map/
│       ├── ParkingMapCanvas.tsx                    # Reusable Leaflet map with Light/Dark tiles, price-pill markers, safe DOM popups
│       ├── LocationPickerMap.tsx                   # Click-to-place & draggable marker + geocode search picker
│       └── PlotDetailDrawer.tsx                    # Slide-over showing address, allowed vehicles, fee table, backend Fee Calculator widget, amenities, owner notes & Go to location CTA
└── pages/
    ├── auth/
    │   ├── LoginPage.tsx                           # Unified login for Customer, Parking Owner & Admin
    │   └── RegisterPage.tsx                        # Unified registration with Customer vs Parking Owner selector + OTP
    ├── owner/
    │   ├── OwnerLayout.tsx                         # Owner shell (Dashboard, Add Plot, View Map, Account Setup, Password)
    │   ├── OwnerAccountSetupPage.tsx
    │   ├── OwnerDashboardPage.tsx
    │   ├── ParkingPlotFormPage.tsx
    │   └── OwnerPortal.module.css
    ├── map/
    │   ├── ParkingMapPage.tsx                      # Publicly viewable interactive map page (/map) with account-gated Go to location
    │   └── ParkingMapPage.module.css
    └── admin/
        ├── AccountManagementPage.tsx               # Unified Admin table for CUSTOMER, PARKING_OWNER & ADMIN accounts
        └── ParkingPlotModerationPage.tsx           # Admin plot moderation queue (SUSPEND / RESTORE, mandatory note <= 1000 chars)
```

### 8.4 Interactive Map Experience (`/map`)

- **Public Browsing + Customer-Gated "Go to location" (Google Maps Redirect)**:
  - Anyone (including unauthenticated visitors) can open `/map`, search/filter plots, and inspect plot details, vehicle fees, photos (`/storage/parking_image/**`), and owner notes.
  - Both the pin popup and `PlotDetailDrawer.tsx` display a **"Go to location"** action button:
    - **Signed-in Account (`CUSTOMER`, `PARKING_OWNER`, `ADMIN`)**: Clicking **"Go to location"** redirects to Google Maps (`https://www.google.com/maps/dir/?api=1&destination=${plot.latitude},${plot.longitude}` opened in a new tab with `target="_blank"` and `rel="noopener noreferrer"`).
    - **Unauthenticated Visitor**: Clicking **"Go to location"** (labeled **"Sign in to Go to Location"** with a clear prompt) redirects to `/login?next=/map?plotId=${plot.plotId}` so the customer signs in or creates an account first and returns directly to that selected plot.
- **Price-Pill Markers**: Each published plot renders a custom Leaflet `DivIcon` pill displaying its starting fee (or the active fee for the selected vehicle type filter), e.g., `5k₫` or `20k₫/h`.
- **Click Popup & Detail Drawer**:
  - Quick popup shows Plot Name, Address, Starting Fee, Allowed Vehicle Icons, **"View Full Details"**, and **"Go to location"**.
  - Full slide-over drawer displays: Plot Name, 24/7 or Operating Hours badge, full address + copy button + **"Go to location"** (Google Maps) button, **Allowed Vehicle Types & Fee Schedule Table** (pricing model, base fee, extra hour, daily cap, overnight, monthly, slot capacity, fee note), an interactive **Parking Fee Calculator** widget (select vehicle type + check-in/check-out time or duration, calling `POST /api/v1/public/parking-plots/{plotId}/calculate-fee` on the backend to render the exact total fee, itemized breakdown, and monthly pass recommendation), **Amenities** chips, highlighted **"Additional Information from Owner"** callout box, photo gallery, and owner business contact phone.
- **Search & Filters**: Keyword search (plot name, street, ward/district, city), Vehicle Type pills, Max Fee range filter, `Open 24/7` & amenity toggles, **"Near Me"** browser geolocation, and `/map?plotId={id}` deep linking from Owner Dashboard.
- **Theme Sync**: Uses [useTheme.ts](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/frontend/src/hooks/useTheme.ts) to switch between CartoDB Voyager (Light) and CartoDB Dark Matter (Dark) map tiles.

---

## 9. Validation, Security & Edge-Case Matrix

| Concern | Handling Strategy |
| --- | --- |
| **Unauthenticated access to customer services (Guest Mode removal vs. public `/map`)** | Unauthenticated visitors can browse `/map` read-only (`GET /api/v1/public/parking-plots/**`, `/vehicle-types`, `POST .../calculate-fee`), while clicking **"Go to location"** or visiting `/customer/*` redirects to `/login?next=...`. `SecurityConfig` returns `401 Unauthorized` on `/api/v1/geocode*`, `/api/v1/customer/**`, `/api/v1/me/**`, `/api/v1/owner/**`, and `/api/v1/admin/**`. `POST /api/v1/public/feedback` and guest UI components are deleted. |
| **Privilege escalation during self-registration** | `/api/v1/auth/register*` strictly permits only `accountType IN ('CUSTOMER', 'PARKING_OWNER')`; requesting `ADMIN` returns `403 Forbidden`. |
| **Duplicate email across account types** | `UNIQUE (email)` on `account` enforces one `account_type` per email address (`409 Conflict` with actionable error). Seed data email collisions are cleaned in `V3` and `MainParkingDB_SeedData.sql`. |
| **Owner attempts plot setup before completing account info** | `OwnerProfileGuard` redirects UI to `/owner/setup-account`; `ParkingPlotService` returns `403 OWNER_PROFILE_INCOMPLETE`; DB `CK_account_owner_profile_gate` + `trg_parking_plot_owner_check` prevent uncompleted owners from creating/publishing plots. |
| **Role isolation (`CUSTOMER` vs `PARKING_OWNER` vs `ADMIN`)** | Every controller explicitly declares `@PreAuthorize(...)` (`hasRole('ADMIN')`, `hasRole('PARKING_OWNER')`, `hasRole('CUSTOMER')`, or `hasAnyRole(...)`); verified by `SecurityRealmIsolationTest`. |
| **Cross-owner IDOR** | All `/api/v1/owner/parking-plots/{plotId}` endpoints verify `plot.getOwner().getAccountId().equals(principal.accountId())`. |
| **Invalid coordinates, vehicle fees, names, or input formats** | Full **Section 7.7** field validation rules enforced across UI and Bean Validation (`400 VALIDATION_ERROR` with `fieldErrors`), including English/Vietnamese `name` validation (`ENGLISH_VIETNAMESE_NAME_REGEX`), `latitude ∈ [-90, 90]`, `longitude ∈ [-180, 180]`, fees `>= 0`, `baseFee == 0` when `FREE`, unique `(plot_id, vehicle_type_id)`, and >= 1 active vehicle fee before `PUBLISHED`. |
| **XSS in `additional_info` / `fee_note` / `moderation_note` / plot names** | React escapes text nodes by default (zero `dangerouslySetInnerHTML`); Leaflet popups build DOM nodes via `textContent` (never raw HTML string interpolation of owner input). |
| **Geocoding rate limit & resilience** | `/api/v1/geocode` guarded by `RedisRateLimiter` + 24h Redis cache; manual map click/drag always works even if Nominatim is offline. |
| **Photo upload hardening (`storage/profile_image` & `storage/parking_image`)** | Both `ProfileImageStorageService` ([storage/profile_image](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/storage/profile_image)) and `ParkingPlotStorageService` ([storage/parking_image](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/storage/parking_image)) dynamically read `system_config` (`PROFILE_IMAGE_MAX_SIZE_MB`, `PROFILE_IMAGE_ALLOWED_TYPES`, `PARKING_IMAGE_MAX_SIZE_MB`, `PARKING_IMAGE_ALLOWED_TYPES`, `PARKING_IMAGE_MAX_COUNT`), enforce canonical path-traversal checks (`resolve().normalize().startsWith(rootDir)`), verify both file extension and magic-byte/MIME signature (blocking unsafe formats such as `.svg`), and store randomized UUID filenames. |

---

## 10. Phased Implementation Roadmap

### Phase 1 — Unified `account` Schema, Guest Mode Removal & Backend Core Refactor
1. Create `V3__unified_account_no_guest_and_parking_setup.sql` (including `moderation_note VARCHAR(1000)`, `system_config.config_value VARCHAR(255)`, and the 5 image upload config keys) and update [MainParkingDB.sql](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/database/db/MainParkingDB.sql) & [MainParkingDB_SeedData.sql](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/database/db/MainParkingDB_SeedData.sql) per Section 5.3 (13-table DAG truncate, deduplicated emails, PBKDF2 hashes, removal of legacy roles/guest records, and full mock data for `ADMIN`, completed/incomplete/inactive `PARKING_OWNER`, `CUSTOMER`, 11 HCMC `parking_plot` listings across all statuses, all 4 `pricing_model` fee schedules, all 8 amenities, sample plot photos, customer-only feedback, blacklist, audit logs, and notifications).
2. Configure `AppProperties.Storage` (`profileImageDir`, `parkingImageDir`), `application.yaml`, and `WebMvcConfig` static resource handlers (`/storage/profile_image/**` and `/storage/parking_image/**`).
3. Update `InputPatterns.java` to `ENGLISH_VIETNAMESE_NAME_REGEX` and implement `Account.java` + `AccountType` + `AccountRepository` + `AccountSpecifications` + `AccountMapper` + `AccountService` + `ProfileImageStorageService` (enforcing `PROFILE_IMAGE_*` `system_config`), replacing separate `Customer` and `Staff` identity entities.
4. Refactor `SecurityConfig`, `AuthCookieSupport`, `RedisSessionService`, `AccountTokenAuthenticationFilter`, `AccountPrincipal`, and `SystemConfigController`/`Service` (supporting the 5 image config keys) to the 2-chain single-`SP_AUTH` model.
5. Update `SupportCase`, `FeedbackController`/`Service` (remove `POST /api/v1/public/feedback` and guest fields), `BlacklistEntry`/`Controller` (retire anonymous public blacklist check), `AuditLog`, `OperationalException`, `Analytics`, and `SystemNotification` to reference `account(account_id)` and `('CUSTOMER', 'PARKING_OWNER', 'ADMIN')`.

### Phase 2 — Unified Auth, Owner Mandatory Setup, Fee Engine & Parking Plot Backend APIs
1. Build unified `AuthController` + `AuthService` (`/api/v1/auth/login`, `/register/otp`, `/register` with `CUSTOMER`/`PARKING_OWNER` validation, `/google`, `/me`, `/refresh`, `/logout`, password reset) and `AccountSelfController` (`POST /api/v1/me/profile/picture`).
2. Build `OwnerProfileController` + `OwnerProfileService` (`/api/v1/owner/profile` updating `Account` owner fields and setting `profileCompleted = true`).
3. Build `parkingplot` package (`VehicleType`, `ParkingPlot`, `ParkingPlotVehicleFee`, `ParkingPlotAmenity`, `ParkingPlotPhoto`, `ParkingPlotSpecifications`, `ParkingPlotService` with Section 4.2 state machine + Section 7.7 validations + hard `profileCompleted` gate, `ParkingPlotStorageService` enforcing `PARKING_IMAGE_*` `system_config` in `storage/parking_image`, `GeocodingService`) + `OwnerParkingPlotController`, public read-only + auth geocoding `ParkingMapController`, `AdminParkingPlotController` (requiring `moderationNote` <= 1000 chars on both `SUSPEND` and `SUSPENDED -> PUBLISHED` `RESTORE`), and `AccountManagementController`.
4. Build `parkingplot/fee/` (`ParkingFeeCalculatorEngine`, `ParkingFeeCalculationService`, DTOs) and wire `POST /api/v1/public/parking-plots/{plotId}/calculate-fee` in `ParkingMapController`.
5. Update `SecurityRealmIsolationTest` and add MockMvc/unit/DataJpa tests covering public map read-only access, unauthenticated `401` on protected/geocoding APIs, wrong-password/locked-account `401`/`403`, field validation `400` (including English/Vietnamese name validation), state transition guards (`403`/`409`, mandatory restore note), `ParkingFeeCalculatorEngine` pricing scenarios, OTP registration, mandatory profile gate, dynamic `system_config` image upload enforcement, and Admin moderation.

### Phase 3 — Frontend Unified Auth, Guest Mode Removal & Owner Setup Portal
1. Consolidate `useAuth.ts` (remove `useCustomerAuth.ts`) and update `ProtectedRoute.tsx`, `PublicOnlyRoute.tsx`, `App.tsx`, `endpoints.ts`, and `vite.config.ts` (`/storage` proxy).
2. Remove Guest badge/popover from `NavBar.tsx` / `NavBar.module.css`, remove guest feedback logic from `FeedbackPage.tsx`, and retire anonymous `CustomerEntryPage.tsx`.
3. Build unified `LoginPage.tsx` (preserving `?next=` redirect) and `RegisterPage.tsx` (with Customer vs. Parking Owner selector), and update `HomePage.tsx` CTAs.
4. Install `leaflet` + `@types/leaflet`; build `OwnerProfileGuard.tsx`, `OwnerLayout.tsx`, `OwnerAccountSetupPage.tsx`, `OwnerDashboardPage.tsx`, `LocationPickerMap.tsx`, and 4-step `ParkingPlotFormPage.tsx` (reading dynamic image config limits from `/api/v1/public/config`).

### Phase 4 — Interactive Map (`/map`), Fee Estimator, Google Maps Redirect & Admin Console Updates
1. Build `ParkingMapCanvas.tsx`, `PlotDetailDrawer.tsx` (with interactive Fee Calculator widget calling `POST /api/v1/public/parking-plots/{plotId}/calculate-fee`), and `ParkingMapPage.tsx` (`/map`, publicly viewable) with search, vehicle type/max fee/amenity filters, Near Me, `/map?plotId=` deep linking, and account-gated **"Go to location"** Google Maps redirect.
2. Update `AdminLayout`, `AccountManagementPage.tsx` (unified `account` management), `ParkingPlotModerationPage.tsx` (`/admin/parking-plots`, enforcing mandatory <= 1000-char moderation note for both `SUSPEND` and `RESTORE`), `SystemConfigPage.tsx` (adding parking & profile image max size, allowed extension types, and max parking image count controls), `CustomerFeedbackPage.tsx`, `BlacklistPage.tsx`, `ProfilePage.tsx`, and `AccountPasswordResetPage.tsx` (including profile avatar upload to `storage/profile_image`).

### Phase 5 — Seed Data Verification & End-to-End QA
1. Verify all 13 tables in [MainParkingDB_SeedData.sql](file:///d:/Project/Test%20Gemini/parking-building-management-system-3w/database/db/MainParkingDB_SeedData.sql) load cleanly via Flyway & seed scripts with valid constraints/sequences: `ADMIN`, `PARKING_OWNER` (completed, incomplete & inactive), deduplicated `CUSTOMER`, `system_config` image keys, `vehicle_type`, 11 HCMC `parking_plot` rows across `PUBLISHED`/`DRAFT`/`PAUSED`/`SUSPENDED`/`ARCHIVED`, `parking_plot_vehicle_fee` (`HOURLY`/`FLAT_PER_ENTRY`/`DAILY`/`FREE`), `parking_plot_amenity`, `parking_plot_photo`, customer-only `support_case`, `blacklist_entry`, `audit_log`, and `system_notification`.
2. Run `./mvnw test`, `npm run build`, and `npm run lint`.
3. Execute all verification scenarios below.

---

## 11. Verification & Acceptance Checklist

| # | Acceptance Scenario | Expected Result |
| --- | --- | --- |
| 1 | Unauthenticated visitor opens `/map`, clicks **"Go to location"**, or navigates to `/customer/feedback` | Visitor **can** browse `/map`, filter plots, and view fees & owner notes (zero Guest badge in `NavBar`). Clicking **"Go to location"** or opening `/customer/feedback` redirects to `/login?next=...`; `/api/v1/customer/feedback` returns `401 Unauthorized`. |
| 2 | New Customer signs up at `/register` (`accountType = CUSTOMER`) with OTP, opens `/map`, and clicks **"Go to location"** | Row created in `account` (`account_type = 'CUSTOMER'`, `profile_completed = true`), signed in via `SP_AUTH`, returns to `/map`; clicking **"Go to location"** redirects to Google Maps (`https://www.google.com/maps/dir/?api=1&destination={lat},{lng}`), and `/customer/feedback` works. |
| 3 | Login error & validation checks (`POST /api/v1/auth/login`, `/register`, `/reset-password`) | Wrong email/password returns `401 INVALID_CREDENTIALS` and increments `failed_attempts`; locked/inactive/suspended account returns `403 ACCOUNT_LOCKED` / `ACCOUNT_INACTIVE`; mismatched passwords return `400 PASSWORD_MISMATCH`; malformed email/OTP/phone returns `400 VALIDATION_ERROR` with `fieldErrors`. |
| 4 | Attempting to register with `accountType = ADMIN`, `MANAGER`, `STAFF`, `ATTENDANT`, or `GUEST` | Rejected by backend (`403 FORBIDDEN_ACCOUNT_TYPE` / `400 VALIDATION_ERROR`) and DB `CK_account_type`. |
| 5 | `ADMIN` logs in at `/login` | Redirected to `/admin/dashboard` with full sidebar access to System Overview, Account Management, Customer Feedback, Blacklist & Reports, Parking Plots Moderation, Audit Logs, and System Config. |
| 6 | New Parking Owner signs up at `/register` or `/owner/register` (`accountType = PARKING_OWNER`) | Row created in `account` (`account_type = 'PARKING_OWNER'`, `profile_completed = false`), signed in via `SP_AUTH`, redirected to `/owner/setup-account`. |
| 7 | Incomplete `PARKING_OWNER` navigates to `/owner/plots/new` or calls `POST /api/v1/owner/parking-plots` | Redirected to `/owner/setup-account` in UI; rejected with `403 OWNER_PROFILE_INCOMPLETE` by API; blocked by DB `trg_parking_plot_owner_check`. |
| 8 | `CUSTOMER` or `PARKING_OWNER` calls any Admin API (`/api/v1/admin/**`, `/api/v1/system-config`); `CUSTOMER` calls `/api/v1/owner/**` | Rejected with `403 FORBIDDEN`. |
| 9 | `PARKING_OWNER` completes account setup (`name`, `phone`, `businessName`, `identityCard`, `address`) | Updates `account` (`profile_completed = true`), unlocking `/owner/dashboard` and `/owner/plots/new`. |
| 10 | `PARKING_OWNER` registers a parking plot with address, map pin, allowed vehicle types, fees, and additional customer notes | Saved as `PUBLISHED`; immediately visible on `/map` to all visitors and reachable via `/map?plotId={id}`. |
| 11 | Parking plot state transition guards (`PATCH .../status`, `DELETE`, `PATCH .../moderate`) | Publishing with 0 active vehicle fees returns `400 PLOT_MISSING_VEHICLE_FEES`; owner trying `SUSPENDED -> PUBLISHED` returns `403 PLOT_SUSPENDED_BY_ADMIN`; transitioning from `ARCHIVED` returns `409 PLOT_ARCHIVED_TERMINAL`; **suspending OR restoring (`SUSPENDED -> PUBLISHED`) without `moderationNote` returns `400 MODERATION_NOTE_REQUIRED`, and a note > 1000 chars returns `400 VALIDATION_ERROR`**; Admin suspend/restore updates `/map`, `audit_log`, and `system_notification.account_id`. |
| 12 | Admin updates image policies in `/admin/system-config` (`PARKING_IMAGE_MAX_SIZE_MB`, `PROFILE_IMAGE_MAX_SIZE_MB`, `PARKING_IMAGE_ALLOWED_TYPES`, `PROFILE_IMAGE_ALLOWED_TYPES`, `PARKING_IMAGE_MAX_COUNT`), then users upload profile/plot images | Valid images saved to `storage/profile_image/` and `storage/parking_image/{plotId}/` and render in UI; exceeding configured size limit returns `413 FILE_TOO_LARGE`, disallowed extension/MIME returns `415 UNSUPPORTED_IMAGE_TYPE`, and exceeding `PARKING_IMAGE_MAX_COUNT` returns `400 MAX_PHOTOS_EXCEEDED`. |
| 13 | Customer/visitor calculates session fee via `POST /api/v1/public/parking-plots/{plotId}/calculate-fee` (or in `PlotDetailDrawer`) | Backend `ParkingFeeCalculatorEngine` returns accurate `totalFee`, `breakdown[]`, and `monthlyPassRecommended` for `FREE`, `FLAT_PER_ENTRY`, `HOURLY` (with `extraHourFee` & `dailyMaxFee` cap), and `DAILY` sessions; invalid time windows return `400 VALIDATION_ERROR` and unsupported vehicle types return `404 VEHICLE_FEE_NOT_FOUND`. |
| 14 | Name validation on registration, customer profile, and owner account setup | Accepts valid English names (e.g., `"John O'Connor"`) and Vietnamese names with diacritics (e.g., `"Nguyễn Văn An"`), while rejecting digits, emojis, and non-English/non-Vietnamese scripts with `400 VALIDATION_ERROR`. |

---

## 12. Future Enhancements (Ready for Expansion)

- **Online Slot Booking & Real-Time Availability**: Link `parking_plot` and `account` (`account_id`) to future `parking_slot` and `booking` tables directly from the `/map` detail drawer.
- **Customer Reviews & Ratings**: Allow authenticated `CUSTOMER` accounts to rate parking plots and display average ratings on map markers.
- **Spatial Indexing with PostGIS**: Adopt PostGIS `GEOGRAPHY(Point, 4326)` + `GiST` spatial indexes on `parking_plot` when scaling to nationwide plot density.
- **Owner Verification Badge (KYC)**: Optional Admin approval flow to display a "Verified Parking Facility" badge on map listings.
