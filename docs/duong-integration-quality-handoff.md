# Duong - Dashboard, Reports, Integration and Quality Handoff

## Implemented scope

- Dashboard filters: inclusive date range, building, floor, zone, vehicle type, and the revenue sources already derivable from the current schema (`CUSTOMER`, `STAFF`, `WALK_IN`, `MONTHLY_PASS`). Building, floor, and zone options cascade using the current facility hierarchy.
- Dashboard metrics: customers, vehicles, live slot occupancy, sessions, average duration, verified revenue, refunds, other adjustments, and monthly passes.
- Reports grouped by day, ISO-style week start (Monday), month, source, vehicle type, and floor.
- Revenue integrity: only `paid`, `verified`, `completed`, and `success` payment states are treated as settled equivalents already recognized by `PaymentStatus`. Posted refunds and other adjustments are returned in separate totals and are not merged into verified revenue.
- Access checks: dashboard API permits `admin`, `manager`, `staff`, and `attendant`; report/filter APIs permit `admin` and `manager`; audit-log access remains `admin` only. React routes now allow both `admin` and `manager` to open dashboard and reports.
- CSV export covers the summary and all report groupings while escaping spreadsheet formulas.

## Integration contracts intentionally not changed

The team rule requires informing the owning member before changing another module's entity, schema, API contract, or statuses. These gaps were therefore not implemented:

| Owner to inform | Missing contract | Impact on analytics |
|---|---|---|
| Khanh | `Payment` has no `RevenueSource` field and no stored fee breakdown | Source is derived from ticket/monthly-pass and `Booking.source_type`; `OVERDUE_FEE` cannot be reported independently. |
| Bao | Vehicle still has no lifecycle/status field | Vehicle metric uses `created_at` and vehicle type; an "active vehicles" total cannot be isolated safely. |

## Role and audit verification

Verified audit logging already exists for login/logout, booking management actions, QR scans/evidence, payment verification, pricing-rule updates, staff-account changes, system configuration, feedback updates, damage incidents, refund exceptions, and selected slot-state changes.

Before adding audit writes to facility CRUD, monthly-pass administration, customer administration, or any other owner's sensitive workflow, inform that module owner and agree on action codes and target identifiers.

## Shared quality scenarios

| Scenario | Existing coverage / execution path | Integration note |
|---|---|---|
| Duplicate plate | Booking/customer validation flows and database uniqueness | Full owner-approved duplicate-owner behavior still needs Bao's contract. |
| Double booking | `BookingIntegrityTest` exercises overlap and a concurrent booking race against a running SQL Server. | Database integration test. |
| No-show | `BookingExpirationScheduler` expires eligible bookings. | A deterministic scheduler test is still needed from Duy before changing statuses. |
| Overstay | Booking scheduler and checkout paths calculate overstay. | Status/fee assertions require Duy and Khanh handoff. |
| Price revision | `PricingRuleDaoTest` and payment snapshot paths are present. | Historical snapshot acceptance criteria remain Khanh-owned. |
| Delete constraints | Facility controllers use deactivate/state flows in several paths. | Complete constraint matrix requires Khang's final entity relationships. |

## Demo preparation and presentation flow

Use the existing `MainParkingDB.sql` followed by `MainParkingDB_SeedData.sql`; no cross-owner demo rows were added.

1. Sign in as manager and open **Dashboard**.
2. Apply a 30-day range, then narrow from building to floor, zone, and vehicle type.
3. Point out that verified revenue, refunds, and adjustments are separate numbers.
4. Compare live occupancy by floor/zone with the active-session and average-duration metrics.
5. Open **Reports** with the same filters.
6. Review day, week, month, source, vehicle-type, and floor groupings.
7. Export CSV and confirm the selected range appears in the filename.
8. Sign in as staff/attendant to demonstrate dashboard access, then verify reports are denied.
9. Sign in as admin to demonstrate dashboard/report access and the admin-only audit log.

## Release readiness checklist

- Run frontend lint and production build.
- Compile backend and run `AnalyticsFilterTest` plus existing database-free tests.
- With SQL Server and Tomcat running, exercise both analytics APIs using every role.
- Compare a filtered report total with direct settled-payment and ticket queries for the same inclusive date range.
- Run database-backed shared scenarios only in a disposable test database because several suites insert and delete rows.

## Verification performed on 2026-08-11

- Frontend `oxlint`: passed; only pre-existing warnings outside the analytics files were reported.
- Frontend TypeScript and Vite production build: passed.
- Backend Ant compile with JDK 8: passed.
- Database-free tests: `AnalyticsFilterTest` (9/9), `PaymentStatusTest` (32/32), `PaymentCheckoutGuardTest` (15/15), `ParkingExceptionPolicyTest`, and `WalkInRequestValidatorTest` passed.
- Read-only database smoke test: all unfiltered, source-filtered, and combined floor/zone/vehicle queries passed against the configured database (4 floors, 6 zones, 18 sessions in the default 30-day window at execution time).
- The database-mutating `BookingIntegrityTest` and other destructive shared suites were not run because the configured database was not identified as disposable.
- EclipseLink reported existing warnings for committed `.class` files compiled with a newer JDK (`BookingDAO`, `SystemConfigDAO`, and `DbUtils`); analytics queries still completed successfully. These binaries should be removed or rebuilt by their owners after coordination.

## Integration follow-up on 2026-08-12

- The new `Building` entity and `Floor.building_id` contract from the facility module were integrated into dashboard/report filters without changing the facility write model.
- The new parking-slot `rate_plan_id` relationship and Duy's documented booking/no-show/overstay contract are present on `main`; neither requires a new Dashboard/Reports field in the current Duong task scope, so no cross-owner write logic was added.
- `buildingId` is validated by `AnalyticsFilter`, accepted by both analytics endpoints, applied to slot/session/payment/adjustment/monthly-pass queries, and exposed through cascading Building -> Floor -> Zone selectors.
- `AnalyticsFilterTest` now covers a positive building identifier and rejects an invalid one.
- Full frontend production build is currently blocked by pre-existing incomplete Vehicle/Monthly Pass changes in `useBookingFlow.ts` and `MyPassesPage.tsx`; their owners must finish or revert those changes before release. Analytics lint has no new warning.
- Backend compile and Java test execution could not be repeated on this workstation because both `ant` and `javac` are unavailable. The database-free `AnalyticsFilterTest` and read-only integration smoke test were updated for the Building contract and must be run on a workstation with the project JDK.
