# SmartParking - Parking Building Management System

SmartParking is a full-stack parking building management system for customer accounts, feedback support, blacklist enforcement, staff operations, and management reporting.

The repository contains two active applications that run together during development, plus the archived legacy backend:

- `frontend/`: React 19 + TypeScript single-page application, served by Vite on port `5173`.
- `backend/`: Spring Boot 4.2.0 / Java 25 REST API, backed by PostgreSQL (`mainparkingdb`), Flyway, and Redis, served on port `8080`.
- `Old Backend/`: Archived legacy Java EE Servlet 4.0 / Ant / Tomcat (`/Parking_Slot`) backend.

> This is an educational/demo project. Review the [security notes](#security-and-production-readiness) before sharing or deploying it to production.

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

- View public portal information and submit feedback with auto-filled customer profile details and attachments.
- Register customer accounts with email OTP, log in with password or Google OAuth (JWKS + anti-replay nonce verification).
- Self-service customer dashboard for managing feedback history, email change OTP, password, and profile settings.
- Sliding-window Redis session persistence for logged-in customer and staff sessions.

### Staff operations

- Sign in with a staff account or a linked Google account.
- View the operational dashboard (new customers, feedback, blacklist signals, and recent activity feed).
- Manage customer blacklist entries and violation reports across staff roles.
- Manage customer feedback items and operational exceptions.

### Manager and administrator operations

- View analytics and comparative reports across customer and operational signals.
- Manage system configuration and exception workflows.
- Review and update customer feedback with staff notes and extended processing statuses (`OPEN`, `IN_PROGRESS`, `RESOLVED`, `REJECTED`).
- Create, edit, lock, unlock, soft-delete, and re-role staff accounts (administrator only).
- Record important actions in the audit log.

## Architecture

```mermaid
flowchart LR
    Browser["React SPA - Vite (:5173)"]
    API["Spring Boot 4.2.0 REST API (:8080)"]
    Security["Dual-Realm Spring Security + Redis"]
    DB[("PostgreSQL (mainparkingdb + Flyway)")]
    External["Google JWKS, Gmail SMTP (Thymeleaf)"]

    Browser -->|"HTTP via Vite /api & /uploads proxy"| Security
    Security --> API
    API -->|"Spring Data JPA + Specifications"| DB
    API --> External
```

## Technology stack

| Layer | Technology |
|---|---|
| Frontend | React 19, TypeScript, React Router 7 |
| Frontend tooling | Vite, Oxlint |
| UI | Bootstrap 5.3, Bootstrap Icons, CSS Modules |
| Backend | Java 25 (Virtual Threads), Spring Boot 4.2.0, Spring Security, Spring WebMVC |
| Persistence | Spring Data JPA (Hibernate), Flyway (`12.11.0`), Lombok, MapStruct |
| Database & Cache | PostgreSQL (`mainparkingdb`), Redis (sessions, OTPs, nonces, online staff, rate limits) |
| Email & Templates | Spring Mail (`JavaMailSender`), Thymeleaf (`@Async` on Virtual Threads) |
| Integrations | Gmail SMTP, Google Identity Services (OAuth2 JOSE `NimbusJwtDecoder`) |

## Project structure

```text
parking-building-management-system-3w/
|-- backend/                       # Spring Boot 4.2.0 / Java 25 backend
|   |-- pom.xml
|   `-- src/
|       |-- main/
|       |   |-- java/com/parking_service/parking_service/
|       |   |   |-- auth/          # Staff & customer login, OTP, Google OAuth, reset
|       |   |   |-- staff/         # Staff management & /api/v1/me/*
|       |   |   |-- customer/      # Customer management & /api/v1/customer/*
|       |   |   |-- blacklist/     # Blacklist entries, reports, public check
|       |   |   |-- feedback/      # Feedback cases & multipart attachment storage
|       |   |   |-- operationalexception/
|       |   |   |-- notification/
|       |   |   |-- audit/
|       |   |   |-- analytics/
|       |   |   |-- systemconfig/
|       |   |   `-- common/        # SecurityConfig, Redis services, MailService, @FlexiblePayload
|       |   `-- resources/
|       |       |-- application.yaml
|       |       |-- db/migration/  # Flyway V1 & V2 SQL migrations
|       |       `-- templates/mail/
|       `-- test/                  # JUnit 6 & MockMvc tests
|-- frontend/                      # React + TypeScript frontend (Vite)
|-- database/                      # PostgreSQL schema & seed scripts
|-- docs/                          # Refactor plans, diagrams, Postman, and guides
`-- Old Backend/                   # Archived legacy Java EE / Ant / Tomcat backend
```

## Prerequisites

- **JDK 25** (e.g. Eclipse Temurin 25).
- **Apache Maven 3.10+**.
- **PostgreSQL 12–18** (`mainparkingdb` database).
- **Redis 6+** (`localhost:6379`).
- **Node.js `20.19+` or `22.12+`** and npm.

Default local ports:

| Service | URL/port |
|---|---|
| PostgreSQL | `localhost:5432` (`mainparkingdb`) |
| Redis | `localhost:6379` |
| Spring Boot backend | `http://localhost:8080` |
| Vite frontend | `http://localhost:5173` |

## Local setup

### 1. Clone the repository

```bash
git clone <repository-url>
cd parking-building-management-system-3w
```

### 2. Initialize PostgreSQL

Create the `mainparkingdb` database and load the schema/seed data:

```text
database/db/MainParkingDB.sql
database/db/MainParkingDB_SeedData.sql
```

Flyway (`baseline-on-migrate=true`) will automatically apply `V2__allow_deleted_staff_status.sql` on startup.

### 3. Start Redis

```bash
docker run -d --name smartparking-redis -p 6379:6379 redis:7-alpine
```

### 4. Run the Spring Boot backend

Ensure `JAVA_HOME` points to JDK 25, then run:

```bash
mvn -f backend/pom.xml spring-boot:run
```

### 5. Install and run the React frontend

```bash
npm --prefix frontend ci
npm --prefix frontend run dev
```

Open `http://localhost:5173`. `frontend/vite.config.ts` proxies `/api/*` and `/uploads/*` to `http://127.0.0.1:8080`.

## Configuration

Environment variables read by `backend/src/main/resources/application.yaml`:

- `DB_URL` (default `jdbc:postgresql://localhost:5432/mainparkingdb`), `DB_USER`, `DB_PASSWORD`
- `REDIS_HOST` (default `localhost`), `REDIS_PORT` (default `6379`), `REDIS_PASSWORD`
- `SMARTPARKING_SMTP_HOST`, `SMARTPARKING_SMTP_PORT`, `SMARTPARKING_SMTP_USERNAME`, `SMARTPARKING_SMTP_APP_PASSWORD`, `SMARTPARKING_SMTP_FROM_NAME`, `SMARTPARKING_SMTP_USE_MOCK` (automatically logs emails/OTPs in mock mode when credentials are blank)
- `SMARTPARKING_GOOGLE_CLIENT_ID`
- `SMARTPARKING_UPLOAD_DIR` (default `./uploads`)

## Roles and access

Backend authorization via Spring Security (`@PreAuthorize`) is the source of truth.

| Role | Main access |
|---|---|
| `admin` | Full administration, staff management, system configuration, and audit logs |
| `manager` | Dashboard, customer accounts, feedback, blacklist reviews, exceptions, reports, and configuration |
| `staff` | Customer feedback, blacklist reports, customer directory, and staff dashboard |
| `attendant` | Operational dashboard, customer directory, and blacklist reports |

Staff and customer logins issue random 256-bit opaque tokens stored in Redis with an 8-hour sliding TTL (`SP_AUTH` / `SP_CUST_AUTH` `HttpOnly` cookies, `Authorization: Bearer <token>`, or `?token=`). Legacy PBKDF2, SHA-256, and seed plaintext passwords are verified and transparently upgraded to BCrypt on login.

## Main routes and APIs

Base URL: `http://localhost:8080`

| Group | Endpoint | Purpose |
|---|---|---|
| Auth (Staff) | `/api/v1/auth/staff/{login,google,logout,refresh,forgot-password,verify-otp,reset-password}` | Staff auth and OTP password recovery |
| Auth (Customer) | `/api/v1/auth/customer/{login,register,register/otp,google,nonce,forgot-password,verify-otp,reset-password,logout,me}` | Customer registration, login, Google OAuth, and recovery |
| Customer Portal | `/api/v1/customer/{profile,profile/email-otp,password,feedback,notifications}` | Customer self-service endpoints |
| Staff Profile | `/api/v1/me/{profile,password,notifications}` | Signed-in staff profile and notifications |
| Public | `/api/v1/public/{config,blacklist-check,feedback}` | Unauthenticated config, blacklist check, guest feedback |
| Admin / Staff | `/api/v1/{staff,customers,blacklist,blacklist-reports,feedback,refund-exceptions,system-config,audit-logs,notifications,dashboard/staff,reports,reports/filters}` | Staff operations, governance, and analytics |

## Database

The core schema includes 9 PostgreSQL tables:
- Identity: `customer`, `staff`
- Operations & Governance: `support_case`, `case_attachment`, `operational_exception`, `blacklist_entry`, `system_config`, `audit_log`, `system_notification`

## Testing and verification

### Backend

```bash
mvn -f backend/pom.xml test
```

### Frontend

```bash
npm --prefix frontend run lint
npm --prefix frontend run build
```

## Security and production readiness

Before deploying to production:
- Set strong `DB_PASSWORD`, `REDIS_PASSWORD`, and SMTP credentials via environment variables or a secret manager.
- Enable `app.auth.cookie-secure: true` behind HTTPS.
- Restrict `app.cors.allowed-origins` to production frontend origins.
- Replace development seed passwords and review `app.security.protected-super-admins`.

## Documentation

- [Spring Boot Refactor Plan](docs/Refactor/SpringBoot_Refactor_Plan.md)
- [Detailed run guide](docs/old%20school/additional_guide/running-guide.md)
- [Postman collection](docs/old%20school/SmartParking.postman_collection.json)

## Team

- [@phamankhang-gitstack](https://github.com/phamankhang-gitstack)
- [@quocbaophulong-boop](https://github.com/quocbaophulong-boop)
- [@YeeeeetHa](https://github.com/YeeeeetHa)
- [@Phuong-96-dev](https://github.com/Phuong-96-dev)
- [@fkmount](https://github.com/fkmount)
