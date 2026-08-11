# DbUtils → JPA Migration — Test Plan & Results

> **Date:** 2026-08-08  
> **Database:** MainParkingDB @ `localhost:1433` (SQL Server)  
> **JPA Provider:** EclipseLink 2.7.7 (`Parking_SlotPU`)  
> **JDBC Driver:** `com.microsoft.sqlserver.jdbc.SQLServerDriver`

---

## Overview

This document records the pre-migration and post-migration test results for all
files that currently depend on `utils.DbUtils` (raw JDBC). Each file is tested
with specific inputs and the actual outputs are recorded. After JPA migration,
the same tests are re-run to verify behavioural equivalence.

---

## Files Tested

| # | Test Class | Target File(s) | Category |
|---|-----------|---------------|----------|
| 1 | `AuditLogDaoTest` | `dao/AuditLogDAO` | DAO |
| 2 | `SystemConfigDaoTest` | `dao/SystemConfigDAO` | DAO |
| 3 | `VehicleTypeDaoTest` | `dao/VehicleTypeDAO` | DAO |
| 4 | `PricingRuleDaoTest` | `dao/PricingRuleDAO` | DAO |
| 5 | `SlotSocketGridTest` | `websocket/SlotSocket` | WebSocket |
| 6 | `QrCardServiceTest` | `service/QrCardService` | Service |
| 7 | `QrPreviewServiceTest` | `service/QrPreviewService` | Service |
| 8 | `OcrPersistenceServiceTest` | `service/OcrPersistenceService` | Service |

---

## Pre-Migration Test Results

### 1. AuditLogDAO

| # | Test Case | Input | Expected | Actual | Status |
|---|-----------|-------|----------|--------|--------|
| 1.1 | `record()` valid | staffId=`"1"`, action=`"MIGRATION_TEST"`, targetType=`"TEST_MIGRATION"`, targetId=`"99999"`, detail=`"Pre-migration audit log test"` | No exception | _(to be filled after run)_ | ⬜ |
| 1.2 | `listForTarget()` find recorded entry | targetType=`"TEST_MIGRATION"`, targetId=`"99999"` | ≥1 entries, one with action=`"MIGRATION_TEST"` | _(to be filled after run)_ | ⬜ |
| 1.3 | `listForTarget()` non-existent | targetType=`"NONEXISTENT"`, targetId=`"0"` | Empty list | _(to be filled after run)_ | ⬜ |
| 1.4 | `record()` null staffId | staffId=`null`, action=`"NULL_STAFF_TEST"` | No exception (sets NULL) | _(to be filled after run)_ | ⬜ |
| 1.5 | `record()` empty staffId | staffId=`""`, action=`"EMPTY_STAFF_TEST"` | No exception (sets NULL) | _(to be filled after run)_ | ⬜ |

### 2. SystemConfigDAO

| # | Test Case | Input | Expected | Actual | Status |
|---|-----------|-------|----------|--------|--------|
| 2.1 | `getAll()` baseline | _(none)_ | Map with ≥1 entries | _(to be filled after run)_ | ⬜ |
| 2.2 | `getValue()` known key | key=`"LOGIN_MAX_FAILED_ATTEMPTS"` | Non-null string (e.g. `"5"`) | _(to be filled after run)_ | ⬜ |
| 2.3 | `update()` + `getValue()` write/read | key=`"MIGRATION_TEST_KEY"`, value=`"test_value_1"` | `update()`→`true`, `getValue()`→`"test_value_1"` | _(to be filled after run)_ | ⬜ |
| 2.4 | `update()` overwrite | key=`"MIGRATION_TEST_KEY"`, value=`"test_value_2_updated"` | `getValue()`→`"test_value_2_updated"` | _(to be filled after run)_ | ⬜ |
| 2.5 | `getValue()` non-existent | key=`"NONEXISTENT_KEY_XYZ_999"` | `null` | _(to be filled after run)_ | ⬜ |
| 2.6 | `getAll()` includes test key | _(none)_ | Map contains `"MIGRATION_TEST_KEY"` | _(to be filled after run)_ | ⬜ |

### 3. VehicleTypeDAO

| # | Test Case | Input | Expected | Actual | Status |
|---|-----------|-------|----------|--------|--------|
| 3.1 | `getAll()` | _(none)_ | Non-empty list, first entry has `id>0` and non-empty `typeName` | _(to be filled after run)_ | ⬜ |
| 3.2 | Data integrity | _(derived from getAll)_ | All entries have valid `id>0` and `typeName≠null` | _(to be filled after run)_ | ⬜ |

### 4. PricingRuleDAO

| # | Test Case | Input | Expected | Actual | Status |
|---|-----------|-------|----------|--------|--------|
| 4.1 | `getAllRules()` | _(none)_ | Non-empty list with valid `ruleId`, `vehicleTypeName` | _(to be filled after run)_ | ⬜ |
| 4.2 | `getFirstHourPrice()` | `vehicleTypeId`=_(first rule's type)_ | Positive `BigDecimal` | _(to be filled after run)_ | ⬜ |
| 4.3 | `getFirstHourAmount()` | `vehicleTypeId`=_(first rule's type)_ | Positive `long` (>0) | _(to be filled after run)_ | ⬜ |
| 4.4 | `calculateFee()` 2-hour stay | `entry`=now−2h, `exit`=now, `target`=now−1h | `finalAmount>0`, `billedHours≥1`, `overdueFee>0` | _(to be filled after run)_ | ⬜ |
| 4.5 | `calculateFee()` null target | `entry`=now−2h, `exit`=now, `target`=`null` | `overdueFee=0` | _(to be filled after run)_ | ⬜ |

### 5. SlotSocket.getGridJson()

| # | Test Case | Input | Expected | Actual | Status |
|---|-----------|-------|----------|--------|--------|
| 5.1 | Returns valid JSON | _(none)_ | Non-null, starts with `[`, ends with `]` | _(to be filled after run)_ | ⬜ |
| 5.2 | 5×5 grid dimensions | _(none)_ | 5 rows × 5 columns, all values 0 or 1 | _(to be filled after run)_ | ⬜ |
| 5.3 | Consistent results | Called twice | Same JSON or warns about live data | _(to be filled after run)_ | ⬜ |

### 6. QrCardService

| # | Test Case | Input | Expected | Actual | Status |
|---|-----------|-------|----------|--------|--------|
| 6.1 | `resolveForScan()` invalid | `cardCode="FAKE_CARD_XYZ_999"`, `token="fake_token_..."` | `QrCardException(400, "QR_CARD_INVALID")` | _(to be filled after run)_ | ⬜ |
| 6.2 | `resolveForPreview()` invalid | `cardCode="FAKE_CARD_XYZ_999"`, `token="fake_token_..."` | `QrCardException(400, "QR_CARD_INVALID")` | _(to be filled after run)_ | ⬜ |
| 6.3 | `resolveForPreview()` existing | _(first QR_card from DB)_ | `CardTicket` with matching `cardCode` | _(to be filled after run)_ | ⬜ |
| 6.4 | `resolveForScan()` existing | _(first QR_card from DB)_ | `WalkInCardScan` with matching `cardCode` | _(to be filled after run)_ | ⬜ |
| 6.5 | `releaseCard()` | `cardId`=_(from 6.4)_, `ticketId`=_(from 6.4)_, `staffId=1` | Card status becomes AVAILABLE | _(to be filled after run)_ | ⬜ |

### 7. QrPreviewService

| # | Test Case | Input | Expected | Actual | Status |
|---|-----------|-------|----------|--------|--------|
| 7.1 | `loadPreview()` non-existent | `ticketId=99999`, `token="fake"` | `null` | _(to be filled after run)_ | ⬜ |
| 7.2 | `loadPreview()` existing | _(latest ticket with booking)_ | Non-null `PreviewResult`, `slot≠null`, `vehicleType≠null` | _(to be filled after run)_ | ⬜ |
| 7.3 | `loadPreview()` wrong token | _(same ticket)_, `token="WRONG_TOKEN_..."` | `validToken=false` | _(to be filled after run)_ | ⬜ |

### 8. OcrPersistenceService

| # | Test Case | Input | Expected | Actual | Status |
|---|-----------|-------|----------|--------|--------|
| 8.1 | `loadTicketContext()` non-existent | `ticketId=99999` | `null` | _(to be filled after run)_ | ⬜ |
| 8.2 | `loadTicketContext()` existing | _(latest ticket ID)_ | Non-null `TicketContext` | _(to be filled after run)_ | ⬜ |
| 8.3 | `insertOcrLog()` success | staffId=1, detected plate=`"51A-12345"`, confidence=0.95, match=`"MATCH"` | `ocr_id > 0` | _(to be filled after run)_ | ⬜ |
| 8.4 | `insertOcrLog()` null booking | staffId=2, bookingId=null, match=`"MISMATCH"` | `ocr_id > 0` | _(to be filled after run)_ | ⬜ |
| 8.5 | `insertOcrLog()` ticketId=0 | ticketId=0, bookingId=null, action=`"UNKNOWN"` | `ocr_id > 0` | _(to be filled after run)_ | ⬜ |
| 8.6 | `insertOcrLog()` OCR error | ocrStatus=`"OCR_ERROR"`, errorMessage=`"API timeout after 12 seconds"` | `ocr_id > 0` | _(to be filled after run)_ | ⬜ |

---

## Post-Migration Test Results

> _(To be filled after Phase 3 migration is complete. Compare against pre-migration results.)_

### Migration Summary

| File | Migrated To | Status |
|------|------------|--------|
| `dao/AuditLogDAO` | `dao/AuditlogJpaController` | ⬜ |
| `dao/SystemConfigDAO` | `dao/SystemConfigJpaController` | ⬜ |
| `dao/VehicleTypeDAO` | `dao/VehicletypeJpaController` | ⬜ |
| `dao/PricingRuleDAO` | `dao/PricingrulesJpaController` | ⬜ |
| `websocket/SlotSocket.getGridJson()` | `dao/ParkingslotJpaController` | ⬜ |
| `service/QrCardService` | `dao/QrcardJpaController` (new) | ⬜ |
| `service/QrPreviewService` | `dao/TicketJpaController` + composed | ⬜ |
| `service/OcrPersistenceService` | `dao/LicensePlateOcrLogJpaController` (new) | ⬜ |
| `dao_old/*` (9 files) | Deleted (already superseded) | ⬜ |
| `utils/DbUtils.java` | Deleted | ⬜ |

---

## How to Run the Tests

### Prerequisites
- SQL Server running on `localhost:1433`
- Database `MainParkingDB` seeded with test data
- JDBC driver on classpath

### Build & Run
```bash
# Compile all tests
ant compile

# Run individual tests
java -cp "build/web/WEB-INF/classes;lib/*" test.AuditLogDaoTest
java -cp "build/web/WEB-INF/classes;lib/*" test.SystemConfigDaoTest
java -cp "build/web/WEB-INF/classes;lib/*" test.VehicleTypeDaoTest
java -cp "build/web/WEB-INF/classes;lib/*" test.PricingRuleDaoTest
java -cp "build/web/WEB-INF/classes;lib/*" test.SlotSocketGridTest
java -cp "build/web/WEB-INF/classes;lib/*" test.QrCardServiceTest
java -cp "build/web/WEB-INF/classes;lib/*" test.QrPreviewServiceTest
java -cp "build/web/WEB-INF/classes;lib/*" test.OcrPersistenceServiceTest
```

### Expected Output
Each test prints `=== TestName Pre-Migration Test ===` header, individual test
cases with Input/Return, and ends with `ALL PASSED` or exits with code 1 on failure.
