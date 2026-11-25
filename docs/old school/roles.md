Here is the complete list of capabilities for every role in the system, ordered from the highest privilege tier to the lowest:

### 1. Admin (Administrator)
The highest authority in the system. Has **full superset access** to all data and operational flows:
* **Staff Management**: Add new staff accounts, lock/unlock accounts, and change user roles.
* **Global System Settings**: Modify business configuration parameters (windows, thresholds, multipliers) and toggle maintenance mode.
* **Infrastructure Management**: Add/edit floors, manage parking zones, bulk create parking slots, change slot operational states, and manage vehicle types/base fees.
* **Financial Exceptions**: Manage the refund queue and review revenue adjustment logs.
* **Customer Blacklist**: Review staff violation reports and approve/reject them; view, add, edit, and delete official blacklist records.
* **Booking Operations**: Full access (view bookings, approve, edit, cancel, check-in, check-out, and delete logs).
* **Reporting & Tracking**: Run traffic and revenue reports, track vehicles in real-time, and view the immutable security audit logs.
* **QR Scanner**: Scan entry and exit tickets.

---

### 2. Manager
Responsible for day-to-day business operations, pricing control, and general ledger tracking:
* **Booking Control**: Approve new bookings, relocate active vehicles, edit reservation details, and cancel bookings.
* **Pricing Control**: Edit and update hourly pricing rules for weekends, weekdays, or specific vehicle types.
* **Customer Blacklist**: Review violation evidence, approve/reject reports, and manage official blacklist records. Direct blocking is retained for urgent confirmed cases.
* **Feedback Management**: View customer reviews, update status notes, and assign processing states (e.g. resolved, rejected).
* **General Monitoring**: View the administrative dashboard, run operational/occupancy reports, and live track vehicles currently inside the parking building.
* **System Settings**: View global operational constants in **read-only** mode (cannot save changes).
* **QR Scanner**: Scan entry and exit tickets.
* *Note: Restricted from staff management, physical floor/slot creation, refund approvals, and audit logs.*

---

### 3. Staff
Handles customer service, manual lane entries/exits, and operational tasks:
* **Ledger Check-In/Check-Out**: Manually check-in or check-out vehicles directly from the bookings table.
* **Walk-In Booking**: Create immediate, on-the-spot walk-in bookings at the gate.
* **Advance Booking**: Schedule advance reservations on behalf of customers.
* **Customer Blacklist**: View the official blacklist, submit violation reports with evidence, and track the status of reports they submitted. Cannot directly block or unblock customers.
* **QR Scanner**: Scan entry and exit tickets at physical gates.
* *Note: Can view bookings but cannot approve, edit details, cancel, or delete booking history. Restricted from reports, pricing, settings, and staff management.*

---

### 4. Attendant
A gate-level worker focused strictly on vehicle entry/exit processing:
* **QR Scanning**: Use the scanner tool to process ticketed check-ins and check-outs at the gates.
* **Walk-In Booking**: Create immediate walk-in tickets for vehicles arriving without an advance booking.
* **Read-Only Ledger**: View the active bookings ledger to search for reservations.
* **Violation Reporting**: View the official blacklist, submit violation reports with evidence, and track their own reports.
* *Note: Restricted from manual ledger check-ins, creating advance bookings, approving blacklist reports, directly managing the official blacklist, viewing operational reports, changing settings, or modifying other administrative data.*
