# SmartParking - Parking Building Management System

SmartParking is a full-stack parking building management system for guest booking, slot allocation, payment, QR-based check-in/check-out, staff operations, and management reporting.

The repository contains two applications that run together during development:

- `SmartParking/`: React 19 + TypeScript single-page application, served by Vite on port `5173`.
- `src/` + `web/`: Java 8 Servlet/JPA backend, packaged as `Parking_Slot.war` and deployed to Tomcat at `/Parking_Slot`.

> This is an educational/demo project. Mock services and development credentials are present in the current source. Review the [security notes](#security-and-production-readiness) before sharing or deploying it.

## Contents

- [Features](#features)
- [Architecture](#architecture)
- [Technology stack](#technology-stack)
- [Project structure](#project-structure)
- [Prerequisites](#prerequisites)
- [Local setup](#local-setup)
- [Configuration](#configuration)
- [Roles and access](#roles-and-access)
- [Main routes and APIs](#main-routes-and-apis)
- [Database](#database)
- [Testing and verification](#testing-and-verification)
- [Security and production readiness](#security-and-production-readiness)
- [Documentation](#documentation)
- [Team](#team)

## Features

### Guest and customer flows

- View parking capacity, availability, vehicle types, and public pricing rules.
- Search slots by arrival time, departure time, and vehicle type.
- Hold a slot temporarily while completing a booking.
- Prevent overlapping bookings for the same vehicle or slot.
- Validate customer details and Vietnamese license-plate formats.
- Complete public forms (registration, tracking, feedback, cancellation) protected by visual CAPTCHA challenges to prevent automated spam.
- Calculate quotes from vehicle type, duration, pricing rules, and system configuration.
- Pay by cash or online via VNPay with optional face verification.
- Receive and display a QR parking ticket.
- Track or cancel a booking using customer information (with pre-filled contact details for logged-in users).
- Submit feedback with auto-filled customer profile details and attachments.
- Register customer accounts, log in with password or Google OAuth (with RS256 token and anti-replay nonce verification).
- Self-service customer dashboard for managing registered vehicles, dispute records, and parking history.
- Purchase 30-day monthly parking passes with ANPR recognition across vehicle categories.
- Self-service monthly pass portal: pause, resume, renew (+30 days), change registered license plate, or cancel subscriptions.
- Seamless cross-tab session persistence for logged-in customer and staff sessions.
- Use AI-assisted slot selection and the parking assistant chat.

### Staff operations

- Sign in with a staff account or a linked Google account.
- View the categorized operational dashboard (occupancy, awaiting arrivals, upcoming schedule in 24h, future bookings, maintenance, customer signals).
- Scan QR tickets, perform gate check-in/check-out, verify driver face evidence, and capture slot overrides with automatic mismatch tracking and pre-payment surplus display.
- Relocate active bookings when permitted.
- Track vehicles currently inside the facility with real-time slot occupancy and discrepancy alerts across all staff roles.
- Manage customer operational issues queue and assign staff handlers.
- Track customer overstay debts and manage blacklisted accounts.

### Manager and administrator operations

- View occupancy, revenue, traffic, comparative periods, and operational reports.
- Manage parking-slot operational states and dynamic pricing rules with immediate L2 cache invalidation and snapshot-safe revision tracking.
- Manage facility floors, zones (areas), slots, and vehicle types (administrator only).
- Configure zone map layouts (`Motorbike Compact`, `Standard Car`, `Large SUV / Truck`, `VIP & EV Charging`, `Hybrid / Mixed Vehicles`).
- Manage dedicated and hybrid multi-vehicle zones with automatic rate plan and vehicle type synchronization.
- Perform bulk addition of sequential slots (with 3-digit `xxx` code formatting and a 999-slot capacity limit per zone).
- Execute batch actions (enable, disable, maintenance, set available, delete, reassign zone, change vehicle type) on multi-selected slots.
- Real-time slot status polling with operational status controls (available, reserved, occupied, maintenance, inactive).
- Manage system configuration and exception/refund workflows with automated policy validation.
- Review and update customer feedback with staff notes and extended processing statuses (`pending`, `in_progress`, `resolved`, `rejected`, `open`, `closed`).
- Record and investigate physical damage incidents with photo attachments and responsible-party determination.
- Create, edit, lock, unlock, and re-role staff accounts (administrator only).
- Record important actions in the audit log.

### Background processing

While the backend is running, `BookingExpirationScheduler` executes every minute to expire no-show bookings, release reserved slots, and recalculate active overstay durations.

## Architecture

```mermaid
flowchart LR
    Browser["React SPA - Vite"]
    API["Java Servlet API"]
    Service["JPA controllers and business utilities"]
    DB[("SQL Server - MainParkingDB")]
    External["Google Identity, Gmail SMTP, Gemini, VNPay"]

    Browser -->|"HTTP via Vite proxy"| API
    API --> Service
    Service -->|"EclipseLink JPA / legacy JDBC"| DB
    API --> External
```

The React production build is separate from the Java WAR. The Ant build packages the backend only; it does not copy `SmartParking/dist` into `web/`.

## Technology stack

| Layer | Technology |
|---|---|
| Frontend | React 19, TypeScript 6, React Router 7 |
| Frontend tooling | Vite 8, Oxlint |
| UI | Bootstrap 5.3, Bootstrap Icons, CSS Modules |
| Backend | Java 8, Java Servlet (`javax.servlet`) |
| Persistence | EclipseLink 2.7.7, JPA 2.2, JDBC |
| Database | Microsoft SQL Server, database compatibility level 150 |
| Runtime | Apache Tomcat 9 or another `javax.*`-compatible servlet container |
| Backend build | Apache Ant / NetBeans Web Application |
| Integrations | Gmail SMTP, Google Identity Services, Gemini, VNPay |

Backend JAR dependencies are committed under `lib/`. Frontend dependencies are locked by `SmartParking/package-lock.json`.

## Project structure

```text
parking-building-management-system/
|-- SmartParking/                  # React + TypeScript frontend
|   |-- public/                    # Static assets
|   |-- src/
|   |   |-- components/            # Reusable UI components
|   |   |-- hooks/                 # API/auth hooks
|   |   `-- pages/                 # Public, customer, staff, and admin pages
|   |-- package.json
|   `-- vite.config.ts             # Dev proxy to Tomcat
|-- src/
|   |-- conf/persistence.xml       # JPA persistence unit and JDBC settings
|   `-- java/
|       |-- controller/            # Servlets and background scheduler
|       |-- dao/                   # JPA controllers and business queries
|       |-- dto/                   # JPA entities
|       |-- filter/                # API authentication filter
|       |-- test/                  # Standalone Java test programs
|       `-- utils/                 # Auth, email, QR, payment, validation, AI
|-- web/                           # Minimal Java web root and WEB-INF config
|-- database/
|   |-- db/MainParkingDB.sql       # Destructive fresh schema installer
|   |-- db/MainParkingDB_SeedData.sql
|   |-- 2026-07-20_payment_revenue_integrity.sql
|   `-- outdated/                  # Optional/older migrations for reference
|-- docs/                          # Diagrams, reports, Postman, and run guides
|-- lib/                           # Backend compile-time libraries
|-- nbproject/                     # NetBeans project configuration
|-- build.xml                      # Ant build entry point
`-- package.json                   # Frontend shortcut scripts
```

`dao_old/` and `dto_old/` are retained for legacy reference. Current controllers primarily use the JPA classes under `dao/` and `dto/`.

## Prerequisites

- JDK 8.
- Apache Tomcat 9. Do not use Tomcat 10+ unless the backend is migrated from `javax.*` to `jakarta.*`.
- Microsoft SQL Server with compatibility level 150 support (SQL Server 2019 or newer is recommended).
- SQL Server Management Studio or another SQL client.
- Node.js `20.19+` or `22.12+` and npm (required by Vite 8).
- NetBeans with Java Web support, or Apache Ant available from the command line.

Default local ports:

| Service | URL/port |
|---|---|
| SQL Server | `localhost:1433` |
| Tomcat backend | `http://localhost:8080/Parking_Slot` |
| Vite frontend | `http://localhost:5173` |

## Local setup

### 1. Clone the repository

```bash
git clone <repository-url>
cd parking-building-management-system
```

### 2. Create the database

Run these scripts in order:

```text
database/db/MainParkingDB.sql
database/db/MainParkingDB_SeedData.sql
```

For a database created before the walk-in flow, also run
`database/2026-08-03_walk_in_flow.sql` before deploying the updated application.

> [!CAUTION]
> `MainParkingDB.sql` forces an existing `MainParkingDB` into single-user mode, drops it, and recreates it. The seed script also resets development data. Back up any data you need before running either script.

The separate `database/2026-07-20_payment_revenue_integrity.sql` file is an upgrade script for an existing database. Its unique indexes are already included in the current fresh-install schema, so do not run it again after a fresh installation unless you are intentionally validating an older database.

### 3. Configure the backend database connection

Update the local SQL Server connection in both locations used by the current codebase:

- `src/conf/persistence.xml` for JPA controllers.
- `src/java/utils/ParkingConstants.java` for remaining direct JDBC code.

Keep the database name as `MainParkingDB` unless the schema and both connection configurations are changed together.

### 4. Build and run the Java backend

#### NetBeans (recommended for this project)

1. Open the repository as a NetBeans project.
2. Register Apache Tomcat 9 and select it as the project server.
3. Run **Clean and Build**.
4. Run or deploy the project.
5. Verify that `http://localhost:8080/Parking_Slot/api/v1/slots/summary` returns JSON.

#### Apache Ant

```bash
ant clean
ant dist
```

Deploy `dist/Parking_Slot.war` to Tomcat's `webapps/` directory and start Tomcat.

### 5. Install and run the React frontend

From the repository root:

```bash
npm --prefix SmartParking ci
npm run dev
```

Or run the same commands inside `SmartParking/`:

```bash
cd SmartParking
npm ci
npm run dev
```

Open `http://localhost:5173`. The Vite configuration proxies `/api/*` to `http://127.0.0.1:8080/Parking_Slot` and `/Parking_Slot/*` to Tomcat on port `8080`.

If Tomcat uses another port or context path, update `SmartParking/vite.config.ts` before starting Vite.

### Production frontend build

```bash
npm run build
```

The static output is written to `SmartParking/dist/`. Host it with a static web server or add an explicit build/deployment step to copy it into the desired server. Configure SPA history fallback so React routes resolve to `index.html`, and proxy backend requests to the Tomcat application.

## Configuration

### Gmail SMTP and password-reset OTP

Credentials are read from environment variables or JVM properties:

```text
SMARTPARKING_SMTP_USERNAME=<gmail-address>
SMARTPARKING_SMTP_APP_PASSWORD=<gmail-app-password>
```

Non-secret defaults live in `src/java/smartparking.properties`. Useful overrides include:

```text
SMARTPARKING_SMTP_HOST=smtp.gmail.com
SMARTPARKING_SMTP_PORT=587
SMARTPARKING_SMTP_FROM_EMAIL=<sender-address>
SMARTPARKING_SMTP_FROM_NAME=SmartParking
SMARTPARKING_SMTP_STARTTLS=true
SMARTPARKING_SMTP_SSL=false
SMARTPARKING_SMTP_USE_MOCK=false
```

When credentials are absent, the SMTP settings fall back to mock behavior. See `docs/GmailFunc.txt` for the Windows-specific setup notes.

### Google staff sign-in

Configure the public OAuth client ID with `SMARTPARKING_GOOGLE_CLIENT_ID`, or replace the development value in `web/WEB-INF/web.xml`. Only staff email addresses already present in the database can sign in through Google.

Never place a Google client secret in the frontend or repository.

### Gemini features

The assistant and AI slot advisor read `GEMINI_API_KEY`. In the current code, a constant in `ParkingConstants.java` takes precedence over the environment variable; remove that development value before relying on environment-based configuration.

The slot advisor can fall back to a local heuristic when Gemini is unavailable.

### VNPay

`PaymentController` currently uses the real VNPay sandbox through `VNPayService`. To connect a production gateway:

1. Replace and externalize the sandbox TMN code and hash secret used by `VNPayService`.
2. Verify the return URL and reverse-proxy configuration.
3. Test amount and callback-signature validation before deployment.

## Roles and access

Backend authorization is the source of truth. React route guards improve navigation but do not replace controller-level role checks.

| Role | Main access |
|---|---|
| `admin` | Full administration, staff management, facility management (floors, zones, slots, vehicle types), exception/refund handling, and operations |
| `manager` | Dashboard, bookings, parking, pricing, reports, tracking, and configuration |
| `staff` | Booking operations, QR scanning, and the staff dashboard |
| `attendant` | Operational dashboard, booking ledger, and QR/gate workflows |

Staff login creates a random 256-bit opaque token. The backend accepts it through `Authorization: Bearer <token>`, the `SP_AUTH` cookie, or the legacy token query parameter. Sessions are stored in application memory and expire after the configured TTL, so all sessions are lost when Tomcat restarts.

## Main routes and APIs

### React routes

| Route | Purpose |
|---|---|
| `/` | Public home and availability overview |
| `/login` | Staff and customer login with Google OAuth |
| `/customer/register` | Customer account registration |
| `/customer/dashboard` | Customer dashboard, vehicles, and dispute center |
| `/customer/my-passes` | Customer active/expired monthly passes |
| `/forgot-password`, `/reset-password` | OTP password recovery |
| `/customer/book` | Search, hold, and book a slot |
| `/customer/booking-qr` | Display a booking ticket and QR code |
| `/customer/track` | Track bookings with CAPTCHA verification |
| `/customer/cancel-booking` | Customer cancellation with CAPTCHA validation |
| `/customer/feedback` | Submit customer feedback with attachments |
| `/staff/dashboard` | Staff operational dashboard |
| `/staff/walk-in` | Staff-operated walk-in booking, ticket, and immediate check-in |
| `/staff/qr-scanner` | QR and face-based entry/exit operations |
| `/staff/issues` | Customer operational issues queue |
| `/staff/blacklist` | Blacklisted accounts and overstay debt tracking |
| `/admin/dashboard` | Manager/admin operational overview |
| `/admin/bookings` | Booking management ledger |
| `/admin/facility` | Facility management (floors, zones, slots, vehicle types) |
| `/admin/staff-management` | Staff administration |
| `/admin/customer-feedback` | Feedback management and supervisor review |
| `/admin/refund-exceptions` | Exception and refund workflow queue |
| `/admin/reports` | Revenue, traffic, and comparison reports |
| `/admin/vehicle-tracking` | Active vehicle tracking |
| `/admin/damage-incidents` | Facility damage incident tracking |
| `/admin/system-config` | Runtime business configuration |

### Backend API summary

Base URL: `http://localhost:8080/Parking_Slot`

| Group | Endpoint | Purpose |
|---|---|---|
| Auth | `POST /api/v1/auth/login` | Staff and customer password login |
| Auth | `GET/POST /api/v1/auth/google` | Google client config and token exchange |
| Auth | `GET /api/v1/auth/captcha` | Generate registration CAPTCHA |
| Auth | `POST /api/v1/auth/logout` | Revoke the current session |
| Auth | `POST /api/v1/auth/forgot-password` | Send reset OTP |
| Auth | `POST /api/v1/auth/verify-otp` | Verify reset OTP |
| Auth | `POST /api/v1/auth/reset-password` | Store a new password |
| Customer | `/api/v1/customer/auth/*` | Customer profile, registered vehicles, disputes |
| Public | `GET /api/v1/slots/summary` | Capacity summary |
| Public | `POST /api/v1/slots/ai-pick` | Recommend an available slot |
| Slot | `GET /api/v1/slots/status` | Authenticated legacy slot status list |
| Public | `GET /api/v1/vehicle-types` | Vehicle types and base prices |
| Public | `GET /api/v1/pricing-rules/public` | Active public pricing rules |
| Booking | `GET /api/v1/bookings/track` | Track customer bookings |
| Booking | `GET /api/v1/bookings/track/captcha` | Generate tracking CAPTCHA |
| Booking | `GET /api/v1/bookings/list` | Operational booking ledger |
| Booking | `POST /api/v1/bookings/checkin` | Check in a booking |
| Booking | `POST /api/v1/bookings/checkout` | Check out a booking |
| Booking | `POST /api/v1/bookings/relocate` | Move an active booking |
| Booking | `POST /api/v1/bookings/approve` | Approve a booking |
| Booking | `PUT /api/v1/bookings/edit` | Edit a booking |
| Booking | `DELETE /api/v1/bookings/cancel` | Manager cancellation |
| Booking | `POST /api/v1/bookings/customer-cancel` | Public customer cancellation |
| Monthly Pass | `/api/v1/monthly-passes/*` | Monthly pass plans, purchase, renewal, plate update |
| Walk-in | `GET /api/v1/walk-ins/slots` | List live compatible slots for authorized staff |
| Walk-in | `POST /api/v1/walk-ins` | Atomically create and check in a walk-in vehicle |
| Payment | `GET /api/v1/payment/slots` | Find compatible slots |
| Payment | `GET /api/v1/payment/quote` | Calculate a quote |
| Payment | `POST /api/v1/payment/hold` | Acquire a temporary slot hold |
| Payment | `POST /api/v1/payment/hold/renew` | Renew a hold |
| Payment | `POST /api/v1/payment/hold/release` | Release a hold |
| Payment | `POST /api/v1/payment/create` | Create booking/payment data |
| Ticket | `GET /api/v1/ticket/qr` | Read ticket/QR data |
| Gate | `POST /api/v1/scan/qr` | Scan a ticket at entry/exit |
| Admin | `/api/v1/admin/facility/floors` | Manage facility floor entities |
| Admin | `/api/v1/admin/facility/areas` | Manage parking zones and map grid layouts |
| Admin | `/api/v1/admin/facility/slots` | Single slot CRUD operations |
| Admin | `/api/v1/admin/facility/slots/bulk-create` | Bulk addition of sequential slots (999 per zone max limit) |
| Admin | `/api/v1/admin/facility/slots/batch` | Batch operations (enable, disable, delete, reassign zone, change type) |
| Admin | `/api/v1/admin/facility/vehicle-types` | Vehicle type CRUD and safe fallback re-assignment |
| Admin | `/api/v1/admin/slots/*` | List/update slot state |
| Admin | `/api/v1/admin/pricing-rules` | Manage pricing rules |
| Admin | `/api/v1/admin/config` | Manage system configuration |
| Analytics | `GET /api/v1/admin/analytics/filters` | List floor, zone, vehicle-type, and derived revenue-source filters |
| Analytics | `GET /api/v1/admin/reports` | Filtered revenue/session reports grouped by time, source, vehicle type, and floor |
| Analytics | `GET /api/v1/staff/dashboard` | Filtered occupancy, session, customer, vehicle, revenue, adjustment, and pass metrics |
| Admin | `/api/v1/admin/refund-exceptions/*` | Manage exception/refund records |
| Admin | `/api/v1/staff`, `/lock`, `/role` | Manage staff accounts |
| Issues | `/api/v1/customer/issues/*` | Customer operational issue reporting, queues, and escalation |
| Blacklist | `/api/v1/blacklist/*` | Customer account blacklisting and overstay debts |
| Damage | `/api/v1/damage-incidents/*` | Vehicle damage incident logging and investigation |
| Feedback | `POST /api/feedback` | Submit customer feedback |
| Feedback | `GET /api/feedback/captcha` | Generate feedback CAPTCHA |
| Assistant | `POST /api/v1/assistant/chat` | Parking assistant chat |

Import `docs/SmartParking.postman_collection.json` for request examples and a smoke-test workflow.

## Database

The main schema includes:

| Area | Tables |
|---|---|
| People and vehicles | `Customer`, `Staff`, `Vehicle`, `Vehicle_type`, `Vehicle_ownership_history` |
| Parking inventory | `Building`, `Floor`, `Parking_area`, `Parking_slot`, `Slot_hold` |
| Booking & gate access | `Booking`, `Ticket`, `QR_card`, `QR_card_session`, `Parking_log` |
| Billing & passes | `Payment`, `Payment_method`, `Pricing_rules`, `Monthly_pass`, `Monthly_pass_plan`, `Monthly_pass_renewal` |
| Operations & signals | `Customer_issue`, `Issue_attachment`, `Feedback`, `FeedbackAttachment`, `Refund_exception`, `Revenue_adjustment`, `Blacklist`, `Overstay_debt`, `SystemConfig`, `Audit_log` |

Customer details and accounts are managed in `dbo.Customer`, linking vehicle ownership, subscriptions, and dispute records.

Seed data is for local development only. It includes shared/plain-text development passwords that are accepted for backward compatibility. New and reset passwords are stored with PBKDF2-HMAC-SHA256.

## Testing and verification

### Frontend

```bash
npm run lint
npm run build
```

The current frontend build should produce `SmartParking/dist/`. Oxlint may report warnings even when the command succeeds; address them before enforcing warning-free CI.

### Backend

The repository currently has standalone Java test programs rather than a configured JUnit suite:

- `src/java/test/ParkingExceptionPolicyTest.java`
- `src/java/test/CheckoutPaymentGuardIntegrationTest.java`
- `src/java/test/TestLogin.java`

Build the WAR with NetBeans or `ant clean dist`, then use the Postman collection for API smoke testing. Database-backed tests require a running `MainParkingDB` with suitable test data.

Recommended end-to-end scenarios:

1. Two customers attempt to hold the same slot for overlapping times.
2. Cash booking and successful/cancelled VNPay booking.
3. Duplicate QR check-in or invalid check-out.
4. No-show expiration and overstay penalty calculation.
5. Customer and manager cancellation paths.
6. Access to protected routes with each role.
7. Invalid, expired, and resent password-reset OTPs.
8. Slot maintenance or relocation while an active booking exists.

## Security and production readiness

Before deploying or publishing a fork:

- Rotate the development Gemini and VNPay credentials currently present in source control.
- Replace hard-coded database credentials in both JDBC and JPA configuration.
- Move every secret to environment variables, JVM properties, JNDI, or a secret manager.
- Replace plain-text seed passwords and remove real email addresses from test data.
- Persist or centralize session storage if multiple instances or restart-safe sessions are required.
- Restrict CORS instead of returning `Access-Control-Allow-Origin: *` from API controllers.
- Use HTTPS and add the `Secure` attribute to authentication cookies in production.
- Do not pass session tokens in query strings.
- Add rate limiting for login, OTP, public tracking, assistant, and payment endpoints.
- Add automated unit, integration, and end-to-end tests plus CI/CD.
- Configure structured logging, monitoring, backups, and versioned database migrations.
- Add frontend code splitting; the current production JavaScript bundle triggers Vite's large-chunk warning.

## Documentation

- [Detailed run guide](docs/additional_guide/running-guide.md)
- [Postman guide](docs/additional_guide/postman-guide.md)
- [API-to-page mapping](docs/API-to-Page-Mapping.md)
- [Final project document](docs/Smart_Parking_Final_Document.docx)
- [Project backlog](docs/Smart_Parking_Backlog.xlsx)
- [Postman collection](docs/SmartParking.postman_collection.json)
- [Editable system diagrams](docs/primary_diagrams/)
- [Academic paper source](docs/paper_latex/Smart_Parking_Academic_Paper.tex)

## Team

- [@phamankhang-gitstack](https://github.com/phamankhang-gitstack)
- [@quocbaophulong-boop](https://github.com/quocbaophulong-boop)
- [@YeeeeetHa](https://github.com/YeeeeetHa)
- [@Phuong-96-dev](https://github.com/Phuong-96-dev)
- [@fkmount](https://github.com/fkmount)

## Intended use

SmartParking was created for learning, project demonstrations, and simulation of a parking-building workflow. A real deployment requires a security review, load testing, production-grade secret and session management, reliable database backup/migrations, and testing against the actual gate and QR-scanning equipment.
