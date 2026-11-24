# SmartParking - Parking Building Management System

SmartParking is a full-stack parking building management system for customer accounts, registered vehicle directories, feedback support, blacklist enforcement, staff operations, and management reporting.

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

- View vehicle types and public portal information.
- Validate customer details and Vietnamese license-plate formats.
- Submit feedback with auto-filled customer profile details and attachments.
- Register customer accounts, log in with password or Google OAuth (with RS256 token and anti-replay nonce verification).
- Self-service customer dashboard for managing registered vehicles, temporary plate verification requests, feedback history, and profile settings.
- Seamless cross-tab session persistence for logged-in customer and staff sessions.

### Staff operations

- Sign in with a staff account or a linked Google account.
- View the operational dashboard (registered vehicles, new customers, feedback, and blacklist signals).
- Manage customer blacklist entries and violation reports across staff roles.
- Manage customer feedback items and operational exceptions.

### Manager and administrator operations

- View analytics and comparative reports across vehicle types and customer/system signals.
- Manage vehicle types (administrator only).
- Manage system configuration and exception workflows.
- Review and update customer feedback with staff notes and extended processing statuses (`pending`, `in_progress`, `resolved`, `rejected`, `open`, `closed`).
- Create, edit, lock, unlock, and re-role staff accounts (administrator only).
- Record important actions in the audit log.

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
| `admin` | Full administration, staff management, vehicle type management, exception handling, and audit logs |
| `manager` | Dashboard, customer accounts, registered vehicles, feedback, blacklist reports, and configuration |
| `staff` | Customer feedback, blacklist reports, and the staff dashboard |
| `attendant` | Operational dashboard and blacklist reports |

Staff login creates a random 256-bit opaque token. The backend accepts it through `Authorization: Bearer <token>`, the `SP_AUTH` cookie, or the legacy token query parameter. Sessions are stored in application memory and expire after the configured TTL, so all sessions are lost when Tomcat restarts.

## Main routes and APIs

### React routes

| Route | Purpose |
|---|---|
| `/` | Public home and portal overview |
| `/login` | Staff login with Google OAuth |
| `/customer/register` | Customer account registration |
| `/customer/dashboard` | Customer dashboard, vehicles, and settings |
| `/forgot-password`, `/reset-password` | OTP password recovery |
| `/customer/feedback` | Submit customer feedback with attachments |
| `/staff/dashboard` | Staff operational dashboard |
| `/staff/blacklist` | Blacklisted accounts and violation reports |
| `/admin/dashboard` | Manager/admin operational overview |
| `/admin/facility` | Vehicle type management |
| `/admin/vehicles` | Registered vehicles directory |
| `/admin/customers` | Customer accounts and special plate approvals |
| `/admin/staff-management` | Staff administration |
| `/admin/customer-feedback` | Feedback management and supervisor review |
| `/admin/audit-logs` | System audit log viewer |
| `/admin/system-config` | Runtime business configuration |

### Backend API summary

Base URL: `http://localhost:8080/Parking_Slot`

| Group | Endpoint | Purpose |
|---|---|---|
| Auth | `POST /api/v1/auth/login` | Staff password login |
| Auth | `GET/POST /api/v1/auth/google` | Google client config and token exchange |
| Auth | `POST /api/v1/auth/logout` | Revoke the current session |
| Auth | `POST /api/v1/auth/forgot-password` | Send reset OTP |
| Auth | `POST /api/v1/auth/verify-otp` | Verify reset OTP |
| Auth | `POST /api/v1/auth/reset-password` | Store a new password |
| Customer | `/api/v1/customer/*` | Customer profile, registered vehicles, alerts, feedback |
| Public | `GET /api/v1/public/vehicle-types` | Active vehicle types |
| Public | `POST /api/v1/public/blacklist-check` | Public blacklist identifier check |
| Public | `GET /api/v1/public/config` | Public upload limits configuration |
| Admin | `/api/v1/vehicle-types/*` | Vehicle type CRUD and safe fallback re-assignment |
| Admin | `GET /api/v1/vehicles` | Registered vehicles directory |
| Admin | `/api/v1/system-config` | Manage system configuration |
| Analytics | `GET /api/v1/analytics/filters` | List vehicle-type filters |
| Analytics | `GET /api/v1/dashboard/admin`, `GET /api/v1/dashboard/staff` | Filtered customer, vehicle, and operational signal metrics |
| Admin | `/api/v1/refund-exceptions/*` | Manage special plate approval and operational exception records |
| Admin | `/api/v1/staff`, `/lock`, `/role` | Manage staff accounts |
| Blacklist | `/api/v1/blacklist`, `/api/v1/blacklist-reports/*` | Customer account blacklisting and violation reports |
| Feedback | `POST /api/v1/public/feedback`, `/api/v1/feedbacks/*` | Customer feedback submission and management |

Import `docs/SmartParking.postman_collection.json` for request examples and a smoke-test workflow.

## Database

The main schema includes 11 tables across identity, vehicle, support, and operations:

| Area | Tables |
|---|---|
| Identity & auth | `customer`, `staff`, `otp_token` |
| Vehicles | `vehicle_type`, `vehicle` |
| Operations & support | `support_case`, `case_attachment`, `operational_exception`, `blacklist_entry`, `system_config`, `audit_log`, `system_notification` |

Customer details and accounts are managed in `customer`, linking registered `vehicle` records and support cases.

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

- `src/java/test/AnalyticsReadModelIntegrationTest.java`
- `src/java/test/BlacklistAccountGateIntegrationTest.java`
- `src/java/test/TestLogin.java`

Build the WAR with NetBeans or `ant clean dist`, then use the Postman collection for API smoke testing. Database-backed tests require a running `MainParkingDB` with suitable test data.

Recommended end-to-end scenarios:

1. Customer account registration, password login, Google OAuth, and vehicle management.
2. Temporary plate registration and manager approval/rejection workflow.
3. Customer feedback submission with image/video attachments and staff handling.
4. Access to protected routes with each role.
5. Invalid, expired, and resent password-reset OTPs.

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
