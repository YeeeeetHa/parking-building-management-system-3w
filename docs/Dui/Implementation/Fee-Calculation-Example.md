# Fee Calculation Examples — All Coverage Cases

> **Date:** 2026-08-23
> **Applies to:** the simplified pricing model (see `docs/Dui/Plans/Exception.md`).
> **Audience:** dev team — read this before touching billing, quotes, checkout, or overstay code.

This document walks through **every coverage case** of the parking fee calculation for the
**3 vehicle types seeded in `database/db/MainParkingDB_SeedData.sql`**, so the team can
understand exactly how a quote / booking pre-auth / checkout amount is produced.

---

## 1. The inputs that drive the calculation

### 1.1 Pricing rules (single source of truth — `Pricing_rules`)

One **active rule per vehicle type** (first-hour / next-hour / max-daily). The same rule applies
at any time of day, any day of the week. `start_time`, `end_time`, and `day_type` no longer exist.

| `rule_id` | `vehicle_type_id` | Type name | `first_hour_price` | `next_hour_price` | `max_daily_price` | `is_active` |
|---|---|---|---|---|---|---|
| 1 | 1 | Motorbike | 4,000 | 3,000 | 20,000 | 1 |
| 2 | 2 | Sedan | 6,000 | 5,000 | 40,000 | 1 |
| 3 | 3 | SUV | 7,000 | 6,000 | 50,000 | 1 |

Inactive rows 4–6 are retained as historical revisions (audit only — never billed).

`Vehicle_type.price_per_hour` / `price_per_day` were **deleted**; `Vehicle_type` is now
classification-only.

### 1.2 System configuration (read from `SystemConfig` on every call)

| Key | Seed value | Meaning |
|---|---|---|
| `BILLING_ROUNDING_MINUTES` | 60 | Duration is rounded **up** to this unit before pricing. |
| `GRACE_PERIOD_MINUTES` | 30 | Free minutes after the booked departure before overstay charges start. |
| `OVERDUE_FEE_PER_HOUR` | 50,000 | Penalty per overdue hour, added after the grace window. |
| `MIN_PARKING_FEE` | 0 | Floor price (final amount is never lower). |
| `MAX_OVERDUE_DAYS` | *kept* | Abandoned-vehicle threshold (unchanged by this plan). |

### 1.3 The engine (unchanged, `utils/FeeCalculator` + `PricingrulesJpaController.calculateFee`)

```
duration minutes
   → round UP to BILLING_ROUNDING_MINUTES      (roundedMinutes)
   → billedHours = max(1, ceil(roundedMinutes / 60))
   → fullDays  = billedHours / 24
   → remainingHours = billedHours % 24
   → per-day charge  = min(first + next × (h−1), maxDaily)   for h hours
   → baseAmount = fullDays × maxDaily  +  per-day(remainingHours)

   overdueFee   = OVERDUE_FEE_PER_HOUR × ceil( (exit − (target + GRACE_PERIOD_MINUTES)) / 60 )
                  only when target is provided and exit is past target + grace

   finalAmount  = round( baseAmount + peak(0) + overdueFee − discount(0), min fee floor )
```

- `baseFee` = first-hour price (breakdown column).
- `extraHoursFee` = `baseAmount − baseFee` (never negative).
- `peakSurcharge` / `discount` = **always 0** (peak/off-peak model removed).
- Billing is **independent of weekday/weekend and time of day**.

---

## 2. Coverage cases

> All amounts are VND. "2h" means the stay *rounds* to 2 billed hours
> (e.g. 61–120 minutes).

### Case A — First hour only (short stay)

Any stay that rounds to exactly 1 billed hour pays only `first_hour_price`.

| Vehicle type | Stay (entry → exit) | Rounds to | baseAmount | finalAmount |
|---|---|---|---|---|
| Motorbike | 08:00 → 08:15 (15 m) | 1 h | 4,000 | **4,000** |
| Sedan | 08:00 → 08:59 (59 m) | 1 h | 6,000 | **6,000** |
| SUV | 08:00 → 09:00 (1 h) | 1 h | 7,000 | **7,000** |

### Case B — Rounding up to the next billing unit

A stay of **1 h 1 m** is rounded up to 2 billed hours.

| Vehicle type | Stay | Rounds to | Formula | finalAmount |
|---|---|---|---|---|
| Motorbike | 08:00 → 09:01 (61 m) | 2 h | 4,000 + 3,000 | **7,000** |
| Sedan | 08:00 → 09:30 (90 m) | 2 h | 6,000 + 5,000 | **11,000** |
| SUV | 08:00 → 09:05 (65 m) | 2 h | 7,000 + 6,000 | **13,000** |

### Case C — Multi-hour accumulation (before the daily cap)

`baseAmount = first + next × (billedHours − 1)` while below the cap.

| Vehicle type | Stay | Billed h | Formula | finalAmount |
|---|---|---|---|---|
| Motorbike | 08:00 → 11:00 (3 h) | 3 | 4,000 + 3,000×2 | **10,000** |
| Sedan | 08:00 → 12:00 (4 h) | 4 | 6,000 + 5,000×3 | **21,000** |
| SUV | 08:00 → 11:00 (3 h) | 3 | 7,000 + 6,000×2 | **19,000** |

### Case D — Daily cap kicks in

The uncapped amount is clamped to `max_daily_price` once it exceeds the cap.

| Vehicle type | Stay | Billed h | Uncapped | Cap | finalAmount |
|---|---|---|---|---|---|
| Motorbike | 08:00 → 15:00 (7 h) | 7 | 4,000 + 3,000×6 = 22,000 | 20,000 | **20,000** |
| Motorbike | 08:00 → 23:00 (15 h) | 15 | 46,000 | 20,000 | **20,000** |
| Sedan | 08:00 → 16:00 (8 h) | 8 | 6,000 + 5,000×7 = 41,000 | 40,000 | **40,000** |
| SUV | 08:00 → 17:00 (9 h) | 9 | 7,000 + 6,000×8 = 55,000 | 50,000 | **50,000** |
| SUV | 08:00 → 16:00 (8 h) | 8 | 49,000 (just under) | 50,000 | **49,000** |

### Case E — Exactly 24 hours = one full day

A 24-hour stay bills as `1 × max_daily_price` (not 24 hourly units).

| Vehicle type | Stay | Billed h | Formula | finalAmount |
|---|---|---|---|---|
| Motorbike | 08:00 → next day 08:00 | 24 | 1 × 20,000 | **20,000** |
| Sedan | 08:00 → next day 08:00 | 24 | 1 × 40,000 | **40,000** |
| SUV | 08:00 → next day 08:00 | 24 | 1 × 50,000 | **50,000** |

### Case F — Multi-day stays with a partial final day

Full days are charged at `max_daily_price`; the remainder is priced as a partial day.

| Vehicle type | Stay | Billed h | Formula | finalAmount |
|---|---|---|---|---|
| Motorbike | 25 h | 25 = 1 d + 1 h | 20,000 + 4,000 | **24,000** |
| Motorbike | 26 h | 26 = 1 d + 2 h | 20,000 + 7,000 | **27,000** |
| Motorbike | 48 h | 2 d | 2 × 20,000 | **40,000** |
| Sedan | 25 h | 25 = 1 d + 1 h | 40,000 + 6,000 | **46,000** |
| Sedan | 48 h | 2 d | 2 × 40,000 | **80,000** |
| SUV | 25 h | 25 = 1 d + 1 h | 50,000 + 7,000 | **57,000** |
| SUV | 48 h | 2 d | 2 × 50,000 | **100,000** |

### Case G — Overstay after the grace window (booking checkout)

`overdueFee = 50,000 × ceil((exit − (target + 30 m)) / 60)` — added on top of the base amount.
The overstay fee is the **same 50,000 VND/h for all three vehicle types**.

Motorbike, booked departure 09:00:

| Exit time | Base (08:00 → exit) | Overstay computation | overdueFee | finalAmount |
|---|---|---|---|---|
| 09:20 | 2 h → 7,000 | within grace (≤ 09:30) | 0 | **7,000** |
| 09:45 | 2 h → 7,000 | 15 m past grace → ceil(15/60) = 1 | 50,000 | **57,000** |
| 10:00 | 2 h → 7,000 | 30 m past grace → 1 h | 50,000 | **57,000** |
| 10:31 | 3 h → 10,000 | 61 m past grace → ceil(61/60) = 2 | 100,000 | **110,000** |

Same rule for Sedan / SUV — only the base amount differs (e.g. Sedan exiting at 10:00:
11,000 + 50,000 = **61,000**; SUV: 13,000 + 50,000 = **63,000**).

> The quote endpoint passes no target time, so quotes never include overstay fees.
> Overstay appears only at checkout, when the booked departure time is known.

### Case H — No time-of-day / weekday-weekend variation (intentional behavior change)

The same stay now costs the same amount regardless of when it happens:

| Entry | Exit | Old behavior (removed) | New behavior (single active rule) |
|---|---|---|---|
| Tue 08:00 | Tue 10:00 | weekday daytime tariff | Motorbike **7,000** |
| Tue 23:00 | Wed 01:00 | overnight tariff (5,000 first hr) | Motorbike **7,000** (same rule) |
| Sun 08:00 | Sun 10:00 | weekend tariff (5,000 first hr) | Motorbike **7,000** (same rule) |

### Case I — Minimum fee floor (`MIN_PARKING_FEE`)

Seed value is `0`, so no floor applies today. If an admin raises it (e.g. to 5,000):

| Vehicle type | Stay | baseAmount | minimumFee adjustment | finalAmount |
|---|---|---|---|---|
| Motorbike | 15 m → 1 h | 4,000 | +1,000 | **5,000** |
| Motorbike | 2 h | 7,000 | 0 (already above) | **7,000** |

### Case J — No active rule for the vehicle type (fallback safety net)

If a vehicle type has no active rule, `fallbackPrice()` is used as the first-hour price
(and the next-hour price), so billing never crashes:

| Vehicle type | Fallback firstHour | Fallback nextHour | Effective daily cap |
|---|---|---|---|
| Motorbike | 4,000 | 4,000 | 4,000 + 23×4,000 = 96,000 |
| Sedan | 6,000 | 6,000 | 144,000 |
| SUV | 7,000 | 7,000 | 168,000 |
| Other | 10,000 | 10,000 | 240,000 |

### Case K — Revision chain & immutable payment snapshots

1. A booking is confirmed and the `Payment` row stores a snapshot:
   `snapshot_first_hour_price`, `snapshot_next_hour_price`, `snapshot_max_daily_price`,
   `snapshot_rounding_minutes`, `pricing_rule_id`, `rate_revision`.
2. An admin later edits the Sedan rule (e.g. 6,000 → 8,000 first hour). The old rule is
   deactivated and a **new revision row** is created (`revision_no + 1`, `replaces_rule_id`).
3. At checkout, the **paid/confirmed ticket is re-priced from its stored snapshot**, so a
   2-hour Sedan booked before the edit still pays **11,000**, while new bookings quote
   8,000 + 5,000 = **13,000**.

### Case L — Walk-in staff booking consistency

`StaffBookingController` previously computed `hours × Vehicle_type.price_per_hour`. It now
routes through the same `calculateFee(...)` engine, so the walk-in ticket amount always
matches the quote endpoint:

| Walk-in (Sedan) | Ticket amount (now) | `/api/v1/payment/quote` (same window) |
|---|---|---|
| 08:00 → 10:00 | 11,000 | 11,000 |
| 08:00 → 18:00 | 40,000 (capped) | 40,000 |

---

## 3. Quick reference — amount table per vehicle type

| Billed hours | Motorbike (4k/3k/20k) | Sedan (6k/5k/40k) | SUV (7k/6k/50k) |
|---:|---:|---:|---:|
| 1 | 4,000 | 6,000 | 7,000 |
| 2 | 7,000 | 11,000 | 13,000 |
| 3 | 10,000 | 16,000 | 19,000 |
| 4 | 13,000 | 21,000 | 25,000 |
| 5 | 16,000 | 26,000 | 31,000 |
| 6 | 19,000 | 31,000 | 37,000 |
| 7 | 20,000 (cap) | 36,000 | 43,000 |
| 8 | 20,000 | 40,000 (cap) | 49,000 |
| 9 | 20,000 | 40,000 | 50,000 (cap) |
| 12 | 20,000 | 40,000 | 50,000 |
| 24 (1 day) | 20,000 | 40,000 | 50,000 |
| 25 | 24,000 | 46,000 | 57,000 |
| 48 (2 days) | 40,000 | 80,000 | 100,000 |

Overstay (all types): **+50,000 VND per overdue hour** after the booked departure
time + 30-minute grace window.

---

## 4. Where the calculation lives

| Layer | File | Role |
|---|---|---|
| Pure math | `src/java/utils/FeeCalculator.java` | Rounding, per-day cap, min fee, breakdown. **Database-free, unchanged.** |
| Rule lookup + orchestration | `src/java/dao/PricingrulesJpaController.java` | `calculateFee`, `calculateFeeFromSnapshot(WithRateMetadata)`, `reviseRuleAndVehicleInfo`. |
| Quotes | `src/java/controller/payment/PaymentSupport.java` → `GET /api/v1/payment/quote` | Same engine, no target time (no overstay). |
| Booking pre-auth / checkout | `src/java/dao/TicketJpaController.java` | Snapshot at booking; re-price from snapshot at checkout. |
| Walk-in | `src/java/controller/StaffBookingController.java` | `calculateFee` — consistent with quotes. |
| Config values | `GRACE_PERIOD_MINUTES`, `OVERDUE_FEE_PER_HOUR`, `MIN_PARKING_FEE`, `BILLING_ROUNDING_MINUTES` in `SystemConfig` | Read on every call. |

## 5. Regression checklist (what to verify after changes)

- [ ] `GET /api/v1/payment/quote?vehicleType=1&arrivalTime=…&departureTime=…` returns the
      table value above, identical on a weekday and a weekend.
- [ ] Booking stores the rule snapshot on `Payment`; editing the rule later creates a new
      revision and never changes a paid ticket.
- [ ] Checkout past `departure + 30 m` adds 50,000 VND per overdue hour for every vehicle type.
- [ ] Walk-in staff booking amount equals the quote endpoint for the same window.
- [ ] Homepage / Customer Entry / AI assistant show rule-based prices only
      (first-hour / next-hour / max-daily).
- [ ] Admin edits prices in `VehicleTypeTab` and `SystemConfigPage` without day-type /
      time-window fields.
- [ ] `Parking_slot.rate_plan_id` and `Payment.pricing_rule_id` still resolve;
      revenue reports by vehicle type are unaffected.
