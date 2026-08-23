# Facility Management Status and Constraint Logic

This document details the business logic, status propagation rules, and constraint enforcement implemented within the Facility Management module of the Smart Parking system.

## 1. Status Cascading & Deactivation Constraints

The system models a strict hierarchical relationship: **Building -> Floor -> Zone (Area) -> Parking Slot**.

To prevent logical inconsistencies (e.g., an active slot existing inside a deactivated building), the system enforces top-down **status cascades** and bottom-up **deactivation locks**.

### Top-Down Cascading
When a parent entity is set to `INACTIVE` (or `isActive = false`), the system automatically propagates this inactive state downwards to all child entities:
- **Deactivating a Building** sets all its Floors, Zones, and Slots to `INACTIVE`.
- **Deactivating a Floor** sets all its Zones and Slots to `INACTIVE`.
- **Deactivating a Zone** sets all its Slots to `INACTIVE`.

### Bottom-Up Deactivation Locks
Before any parent entity can be successfully deactivated, the system performs a strict safety check on all child `Parkingslot` entities:
- The system checks if **any** slot under the target entity is currently `OCCUPIED` or holds an active future booking.
- If even a single slot is occupied, the entire deactivation request is **blocked**, and the system returns an HTTP 409 Conflict error.

## 2. Removal (Deletion) Constraints

To preserve historical data and maintain referential integrity with past parking sessions and revenue records, destructive deletion (HTTP DELETE) is heavily restricted.

- **Building Deletion:** Blocked if any Floors are assigned to the building.
- **Floor Deletion:** Blocked if any Zones are assigned to the floor.
- **Zone Deletion:** Blocked if any Slots are assigned to the zone.
- **Slot Deletion:** Blocked if the slot is currently `OCCUPIED` or has active reservations.

> **Tip:** The recommended workflow for removing facility components is **Deactivation** (setting `status` to `INACTIVE`) rather than Deletion. Deactivated entities are hidden from operational workflows but preserved for historical auditing.

## 3. Zone Vehicle Type Constraints (Mono-type vs. Hybrid)

A Parking Zone (Area) dictates what type of vehicles can park within its assigned slots.

### Mono-type (Dedicated) Zones
If a zone is configured with a specific Vehicle Type (e.g., `Sedan`, `Motorbike`), it becomes a **Dedicated Zone**.
- The system rigidly enforces that **only** slots matching this exact vehicle type can be created or moved into this zone.
- Any attempt to create a mismatched slot (e.g., a `Motorbike` slot in a `Sedan` zone) will be rejected with an HTTP 400 Bad Request.

### Hybrid / Multi-Vehicle Zones
If a zone's Vehicle Type is set to **`Hybrid / Multi-Vehicle`** (or is left unassigned), it functions as a mixed-use space.
- The system bypasses the zone vehicle type restriction, allowing administrators to freely mix slots of different concrete vehicle types (e.g., `Motorbike`, `Sedan`, `SUV`) within the same Hybrid Zone.
- **Important:** While a **Zone** can be Hybrid, individual **Parking Slots** must always be designated for a concrete physical vehicle classification (`Motorbike`, `Sedan`, `SUV`, etc.). The system strictly prevents creating or assigning slots with a "Hybrid" vehicle type.

## 4. Pricing Rules (Rate Plans)

Pricing in the Smart Parking system is inherently tied to the **Vehicle Type** and optionally customized per **Parking Slot**.

1. **Default Pricing (Vehicle Type Level):**
   - Each `Vehicletype` is associated with **one active** `Pricingrules` row (first-hour / next-hour / max-daily). The same rule applies at any time of day, any day of the week (day-type and time-window tariffs were retired on 2026-08-23).
   - If a slot does not have a specific override, it inherits the active pricing rule of its assigned Vehicle Type.

2. **Slot-Level Overrides:**
   - Administrators can assign a specific `ratePlanId` (a `Pricingrules` record) directly to an individual `Parkingslot`.
   - This allows premium pricing for specific slots (e.g., VIP spots near the elevator) regardless of the general vehicle type rates.
