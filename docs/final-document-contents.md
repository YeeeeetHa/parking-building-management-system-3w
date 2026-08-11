# SmartParking: A Web-Based Parking Facility Management System

**Authors:** Nguyen Dang Quoc Bao, Pham An Khang, Pham Tung Duong, Pham Quoc Duy, Nguyen Vu Duc Phuong  
**Project:** Software Development Project (SWP-SU26) - Software Engineering  
**Institution:** FPT University HCMC, Vietnam  

---

## Abstract
The growth of vehicle ownership in urban areas has created a pressing need for efficient, reliable parking management solutions. This paper documents the design, architecture, and implementation of SmartParking — a full-stack, web-based parking facility management system built on a fully decoupled Java Servlet backend (using the Java Persistence API), a component-based React frontend, and Microsoft SQL Server. The system manages the complete lifecycle of a parking session: advance slot booking with time-window filtering, QR-code-based check-in, dynamic pricing computed by vehicle type and time of day, online payment integration via the VNPay gateway, structured exception handling for refunds and overstay penalties, and automated check-out with slot release. A role-based access model serves four distinct actor types: System Administrator, Parking Facility Manager, Parking Staff, and Customer. This document presents the system's business process analysis, conceptual and physical data models, application architecture, and key implementation decisions, providing a comprehensive reference for both current contributors and future maintainers.

**Keywords:** parking management system, Java web application, Apache Ant, Microsoft SQL Server, QR code, role-based access control, dynamic pricing, WebSocket

---

## 1. Introduction
Urban areas across Southeast Asia and beyond are experiencing sustained growth in private vehicle ownership. This creates mounting pressure on parking infrastructure that was not designed for current demand levels. Facilities relying on manual processes such as paper tickets, cash-only payment counters, and verbal slot assignments may suffer predictable consequences: congestion at entry and exit lanes during peak hours, revenue leakage from unrecorded or mishandled transactions, and a complete absence of real-time visibility into occupancy. These inefficiencies are well-documented in the literature [1] and represent a solvable problem for facilities willing to invest in a management software layer.

SmartParking was developed in response to these operational gaps. The system's primary objective is to digitize the full vehicle lifecycle within a multi-floor parking building. This spans from a customer booking a slot in advance through the active parking session, to payment processing and gate release at departure. Centralizing all operations in a single web application accessible by every staff role simultaneously would eliminate paper-based records, enforce consistent pricing rules, and provide management with a live operational picture.

The system deliberately targets the management and coordination layer rather than the hardware infrastructure layer. Solutions that require dedicated sensors, automated barriers, or license plate recognition cameras [2] carry substantial upfront cost and maintenance burden that many facilities cannot absorb. SmartParking is designed to run on commodity server hardware and be operated by staff on standard workstations, tablet computers, or mobile devices, without any facility-specific hardware procurement.

This paper is organized as follows. Section 2 defines the system's actors and role boundaries. Section 3 describes the three primary business processes, supported by swimlane diagrams. Section 4 presents the conceptual and physical data models and the application architecture. Section 5 details the key technical features: time-window slot filtering, VNPay integration, exception handling, reporting, and the parking slot state machine. Section 6 concludes with lessons learned and future directions.

---

## 2. System Actors and Roles
SmartParking defines four primary actor groups. Role boundaries are enforced at the HTTP request level for protected API endpoints: unauthenticated requests are intercepted by an authentication filter before reaching any servlet, and role mismatches are denied after authentication. This design reduces the risk of privilege escalation through URL manipulation and prevents staff members from accessing administrative functions outside their assigned roles.

### 2.1. System Administrator
The System Administrator holds the broadest scope of access. Their responsibilities focus on system configuration rather than day-to-day parking operations. This includes managing staff accounts and role assignments, configuring supported operational parameters such as booking grace periods and maintenance settings, and reviewing recorded audit history. Relevant administrative actions, including account and role changes, are recorded with the actor, target, timestamp, and action detail.

### 2.2. Parking Facility Manager
The Facility Manager is responsible for the physical and commercial definition of the facility. They create and configure parking areas (floors, zones) and assign vehicle type affinities to each area, define individual slots and set their initial statuses, author and activate pricing rule sets per vehicle type and day type, and review revenue and occupancy reports. They also have authority to override exception cases escalated from staff, such as approving refunds for online-paid cancellations or resolving disputed overstay penalties.

### 2.3. Parking Staff
Parking Staff execute the front-line operations of the facility: conducting walk-in and pre-booked vehicle check-ins, scanning QR-coded tickets at the exit gate for check-out, recording payment outcomes, and handling routine exception cases such as refunds or damage incidents. The staff dashboard is strictly scoped to these functions; pricing configuration, user management, and reporting screens are not rendered in the staff interface at all, rather than simply hidden.

### 2.4. Customer / Driver / Parking User
Customers interact with the system through the unauthenticated public booking interface. They can browse slot availability for a selected time window, select a compatible slot from the live slot map, enter their vehicle details and contact information, and complete payment via VNPay or elect cash-on-arrival. On successful booking confirmation, they are redirected to a confirmation page displaying a unique QR code for use at the entry gate. Customers also have access to a public feedback submission form for post-visit issue reporting, as well as a dedicated self-service cancellation page to cancel their active bookings directly without requiring staff involvement.

---

## 3. Business Processes
The system's core operational logic is organized around three primary workflows: Advance Booking, Check-In, and Check-Out with Payment. These are supported by Space Management (slot and area configuration) and Exception Handling (refunds, damage, overstays, cancellations) as secondary processes. Each primary workflow is depicted as a swimlane diagram below, with lanes corresponding to the Customer, System, and Admin/Staff actors.

### 3.1. Advance Booking
The Advance Booking workflow (Figure 1) begins when a customer submits their vehicle details, contact information, and a desired arrival and departure time window. The system validates the inputs and performs a time-window-aware availability query to identify non-conflicting compatible slots. A 10-minute hold is placed on the selected slot to prevent concurrent bookings during the confirmation step.

The customer then selects a payment method: VNPay (immediate online payment) or Cash (paid on arrival). For VNPay bookings, the system constructs a signed payment request and redirects the customer to VNPay's hosted payment page. On a successful VNPay callback with a verified HMAC-SHA512 signature, the booking is atomically committed, a unique QR ticket is generated, and the customer is redirected to the QR confirmation page. The slot remains Reserved for the duration of the booking window. For cash bookings, the QR ticket is issued immediately pending cash collection at the gate. A background scheduler polls at one-minute intervals and automatically expires bookings whose target arrival time has passed beyond the configured grace period, releasing the reserved slot.

The Admin/Staff lane includes the ability to edit or cancel an ACTIVE booking with a mandatory reason field. Cancellation of a booking paid online triggers a refund review notification to the Facility Manager.

*Figure 1. Swimlane diagram: Advance Booking workflow.*

### 3.2. Check-In
The Check-In workflow (Figure 2) begins when a customer presents their QR code at the entry gate. Staff scan the QR code, and the system authenticates the staff role and parses the ticket ID and QR token from the code. Three sequential validation checks are then applied:
1. The booking must be in ACTIVE status and not cancelled or already completed.
2. The current time must be within the configured grace window around the target arrival time.
3. If a vehicle plate or type was observed and entered by staff, it must match the booking record.

On a successful validation, the system performs an atomic update: the slot status transitions to Occupied, the ticket status is set to CHECKED_IN, the entry staff ID and timestamp are recorded, and the booking status is updated accordingly. Staff then direct the customer to the confirmed slot. If validation fails, the system returns a specific error (late no-show, cancelled booking, plate mismatch) and staff handle the exception by either expiring the booking and releasing the slot, or finding a replacement slot if the original is no longer suitable.

*Figure 2. Swimlane diagram: Check-In workflow.*

### 3.3. Check-Out
The Check-Out workflow (Figure 3) begins when the customer presents the same QR code at the exit gate. The system validates that the ticket is in CHECKED_IN status, the corresponding booking is occupied, and no prior checkout has been recorded for this ticket. A fee calculation is then performed: the base fee uses the first-hour rate from the applicable pricing rule, with subsequent hours billed at the incremental hourly rate, capped at the configured daily maximum. If the actual departure time exceeds the booked departure time beyond the grace period, an overstay penalty is computed and added.

The resulting total is presented to the customer via a prompt. If the booking was already paid via VNPay at the time of booking, this step confirms and records the final amount, which may include an overstay surcharge. If unpaid, the customer can pay at the counter or online. A Payment Required response is returned for online payment flows. On finalization, an atomic checkout is executed: the ticket status transitions to CHECKED_OUT, the booking is marked completed, and the slot is released either to Empty or to Reserved if a future booking already exists for that slot in the next window. Overstay metrics and early checkout refund eligibility are computed and persisted.

*Figure 3. Swimlane diagram: Check-Out and Payment workflow.*

### 3.4. End-to-End Activity Flow
While the swimlane diagrams above separate the business processes by actor and phase, the system's core "QR Parking" algorithmic logic is unified in the End-to-End Activity Diagram (Figure 4). This diagram illustrates the strict control flow of a complete parking lifecycle, abstracting away the actors to focus purely on the sequence of validation conditions, state mutations, and payment decisions. It demonstrates how exceptions—such as invalid QR tokens, expired bookings, or failed VNPay transactions—are caught and resolved before allowing the process to continue.

*Figure 4. Activity diagram of the end-to-end QR parking lifecycle.*

---

## 4. Data Model and System Architecture

### 4.1. Context Diagram
The Context Diagram (Figure 5) establishes the system boundary for the SmartParking Management System, illustrating it as a centralized node that facilitates data exchange with five primary external actors: Customer, Attendant, Staff, Manager, and System Administrator. This high-level architectural view abstracts away internal processing logic and database operations to focus exclusively on external interfaces.

Customers provide booking constraints, vehicle credentials, and payment authorizations to the system, receiving in return QR-based access tickets, slot availability metrics, and transaction receipts. On the operational side, Attendants and Staff transmit gate-level scan events and exception reports (such as vehicle relocation or damage claims) to the central system, enabling real-time slot state synchronization. Concurrently, Managers and Administrators interact with the system to extract aggregated occupancy analytics, adjust dynamic pricing models, and provision role-based access credentials, ensuring seamless facility oversight.

*Figure 5. Context diagram of the processes.*

### 4.2. Use Case Diagram
The Use Case Diagram (Figure 6) delineates the functional scope of the SmartParking platform by mapping specific system capabilities to the defined actor roles. The system architecture enforces strict role-based access control, grouping use cases into discrete operational domains to ensure security, accountability, and streamlined workflows across five primary actors.

*Figure 6. Use case diagram.*

- **Customer:** Encompasses all autonomous self-service features required for managing a parking lifecycle. Users can search for available slots filtered by vehicle type and time window, initiate advance bookings, and securely process payments through the integrated VNPay gateway or opt for cash settlement. Customers may also self-cancel an active booking, submit post-visit feedback, and track their booking and transaction history.
- **Attendants:** Ground-level operations require a highly optimized, high-throughput interface. Their primary responsibilities center on executing QR ticket scans to validate vehicle check-ins and check-outs in real-time. Attendants are also tasked with front-line incident logging, such as reporting vehicle damage or gate malfunctions, which are immediately flagged for administrative review.
- **Parking Staff:** Handle complex exception flows and maintain active oversight of the facility floor. Staff are equipped with the authorization to perform manual check-ins when QR validation fails, relocate vehicles across sectors to optimize space, and monitor real-time slot occupancy statuses.
- **Facility Managers:** Provisioned with comprehensive business oversight capabilities. They hold the authority to override standard system constraints, such as manually canceling bookings in emergency scenarios or resolving disputed refund requests. Furthermore, Managers are responsible for configuring dynamic pricing rules based on time or demand, and generating detailed revenue and occupancy reports to drive business decisions.
- **System Administrator:** Strictly isolated from daily parking operations to focus on system-level configuration and security. Administrators manage the provisioning and revocation of internal staff accounts, assign appropriate authorization levels, and maintain global parameter tuning (such as grace period durations and penalty fee multipliers).

### 4.3. Conceptual Entity-Relationship Model
The conceptual model (Figure 7) captures the primary entities and their relationships as established during the requirements phase. The central operational entity is PARKING_SESSION, which represents a single vehicle occupying a single slot for a defined period. A PARKING_SESSION is associated with exactly one PARKING_SLOT (which belongs to a FLOOR_SECTOR in a PARKING_BUILDING) and exactly one VEHICLE (owned by a CUSTOMER and classified under a VEHICLE_TYPE). Each session generates a PARKING_TICKET (the physical QR artifact) and is eventually settled by a PAYMENT.

PRICING_POLICY entities govern fee computation and are associated with a VEHICLE_TYPE. GATE entities represent physical entry and exit points, recording which gate processed each session. The INCIDENT entity tracks exception cases that would arise during or after a session like refunds, damage claims, revenue adjustments, etc. USER entities with assigned ROLEs represent all internal actors (Admin, Manager, Staff), with Staff linked to both entry and exit gate actions via the session record.

*Figure 7. Conceptual Entity-Relationship model.*

### 4.4. Physical Database Schema
Figure 8 presents selected core tables from the physical schema implemented in Microsoft SQL Server. Additional workflow and configuration tables, including Booking and SystemConfig, are described below.

*Figure 8. Selected core tables in the physical SQL Server database schema.*

- **Booking Table:** The primary record for advance reservations. It stores customer contact details, vehicle information (plate, type), the assigned slot FK, target arrival and planned departure timestamps, payment method (VNPay or Cash), the VNPay transaction reference, and a workflow status covering active, occupied, review, completed, cancelled, and expired cases. Overstay data, including accumulated overstay minutes and the computed penalty, are stored here and populated at check-out time.
- **Ticket Table:** Tracks access credentials and live parking sessions. A ticket can be created from a confirmed booking before entry or through a walk-in flow, and it holds the entry timestamp, a unique-constrained QR payload, the QR token used for validation, entry and exit staff IDs, the check-out timestamp, and workflow statuses such as ACTIVE, CHECKED_IN, CHECKED_OUT, and CANCELED. Ticket and Booking are intentionally decoupled: the Ticket represents the physical session, while the Booking represents the pre-existing commercial agreement. Walk-in tickets can exist without an associated Booking record.
- **Parking_slot Table:** Maintains the real-time operational state of each slot (Empty, Reserved, Occupied, Maintenance, or Blocked), together with its area FK, code, and slot type.
- **Parking_area Table:** Groups slots by zone and carries the vehicle type compatibility mapping.
- **Pricing_rules Table:** Defines time-windowed fee bands: start_time, day_type (Weekday, Weekend, Holiday), vehicle_type_id, first_hour_price, next_hour_price, and max_daily_price, with effective_from and effective_to dates for versioning.
- **Staff Table:** Stores internal user accounts with hashed passwords and role assignments (ADMIN, MANAGER, STAFF, or ATTENDANT).
- **SystemConfig Table:** A key-value store for supported runtime parameters, including booking grace periods, minimum parking fees, overdue fees, capacity thresholds, and maintenance settings.

### 4.5. Application Architecture
SmartParking follows a modern decoupled architecture:

1. **Backend:** A robust RESTful API built on Java Servlets and the Java Persistence API (JPA) with EclipseLink as the persistence provider, managed via Apache Ant. The controller layer consists of Servlets mapped via @WebServlet annotations, which delegate data operations to JPA Controllers (DAOs) via a centralized JpaFactory singleton and return structured JSON responses. All authentication is handled via a shared SessionManager backed by in-memory token storage.
2. **Frontend:** A single-page application (SPA) built with React, TypeScript, and Vite. The frontend employs a suite of reusable UI components (DataTable, StatCard, FormCard, StatusBadge, StepProgress, LoadingSpinner) to ensure consistency across all views. Role-segregated QR Scanner pages for Staff and Admins are implemented as separate routes, sharing a common QrScanner component.
3. **Communication:** The React frontend communicates with the Java backend exclusively via authenticated REST API calls, carrying Bearer tokens in request headers. DTOs carry query results between the backend layers, serialized into JSON and consumed by custom React hooks.
4. **Data Access Layer:** All database operations go through JPA entity managers, managed by a shared EntityManagerFactory in JpaFactory. Each domain has a dedicated JPA controller (e.g., BookingJpaController, TicketJpaController, PricingRulesJpaController) that encapsulates its queries, keeping persistence logic separate from the controller layer.
5. **Real-Time Communication:** Slot map updates are delivered to browser clients via WebSockets, managed by the SlotSocket class at the /ws/slots server endpoint. When a slot state change occurs, a broadcast pushes the updated slot grid to all connected sessions, eliminating client-side polling.
6. **QR Code Engine:** QR codes are generated server-side by a self-contained custom renderer (QrCodePng) that produces a binary PNG without external library dependencies. At the gate, scanning is performed client-side using the html5-qrcode library, which processes frames from the device camera in real time.
7. **Booking Expiry:** A ScheduledExecutorService launched by a @WebListener (BookingExpirationScheduler) polls every 60 seconds to expire no-show bookings past the configured grace period and release their reserved slots.
8. **Email Notifications:** Transactional emails (booking cancellations, refund notifications) are sent via a configurable SMTP email service, with settings sourced from environment variables at startup.

---

## 5. Key Features and Implementation Details

### 5.1. Time-Window-Aware Slot Availability
Accurate slot availability for a future booking window is more complex than checking the current slot status field. A slot may be Empty at this moment but Reserved for a period that overlaps the customer's requested window. A naive query against the current status would present that slot as bookable, leading to a conflict at check-in.

BookingJpaController implements time-window-aware availability and hold queries using NOT EXISTS predicates. These queries exclude slots that have overlapping active Booking records or active Slot_hold records within the requested interval. The overlap condition checks whether an existing arrival is before the requested departure and the existing departure is after the requested arrival. The same guard is applied when a hold is acquired, preventing two customers from claiming the same slot for overlapping windows.

### 5.2. VNPay Sandbox Integration
The VNPay sandbox path is implemented by VNPayService for the VNPay v2.1.0 API. It assembles the required parameters in sorted order, URL-encodes the values using US-ASCII encoding, and computes an HMAC-SHA512 signature over the canonical query string. The current PaymentController configuration supports a local mock VNPay path for development; switching that flag activates the real sandbox URL flow.

The handleReturn method receives the browser return from VNPay after the customer completes payment. It collects the vnp_ parameters, excludes the secure-hash fields from the signed data, re-sorts and re-encodes the remaining values, and recomputes the HMAC-SHA512 signature. When the signature is valid and vnp_ResponseCode is '00', the handler finds the booking by transaction reference, creates the corresponding ticket and payment record, and redirects the customer to the QR confirmation page.

To ensure end-to-end testing could proceed without relying on external sandbox infrastructure, a mock bypass screen was implemented, allowing testers to simulate a successful payment callback locally.

### 5.3. Exception Handling
The system handles five operational exception categories that fall outside the normal check-in/check-out flow:
- **Refund and Financial Adjustments:** Staff can manage refund exceptions for failed bookings or cancellations, maintaining a financial audit trail through a dedicated Refund_exception workflow.
- **Overstay:** If the customer's actual departure time exceeds the booked departure time by more than the grace period, the overstay duration in minutes is recorded and a penalty is added to the base parking fee. Both the overstay minutes and penalty amount are persisted to the Booking record for reporting purposes.
- **Booking Cancellation:** Customers can self-cancel their active bookings via a dedicated cancellation page. Staff or managers can also cancel an ACTIVE booking by selecting a cancellation reason from a controlled list. For online paid bookings, the system flags the cancellation for a management refund review and does not automatically initiate the VNPay refund API call. For cash bookings, the slot is released immediately and the booking is marked CANCELLED. In both flows, a cancellation notification email is dispatched to the customer.
- **Booking Expiry:** A scheduled background task polls for bookings whose target arrival time has passed beyond the configured grace period and for which no checked-in ticket exists. These are automatically transitioned to EXPIRED status, the QR token is invalidated, and the slot is released.
- **Slot Maintenance:** A Facility Manager can transition any slot to Maintenance status at any time, provided it is not currently Occupied. This removes the slot from the availability pool without affecting the count of active sessions in any other slot. The transition back to Empty requires an explicit manager action.

### 5.4. Reporting and Analytics
The management dashboard provides daily and monthly ticket and revenue totals, payment-status breakdowns, revenue by vehicle type and venue, and utilization based on occupied minutes and total slot capacity. Report data is computed server-side from Ticket, Payment, Booking, Vehicle_type, Parking_slot, and Parking_area records. These reports support shift-end reconciliation and capacity planning rather than real-time operational monitoring.

### 5.5. Parking Session and Ticket State Machine
The end-to-end parking session progresses through validation, active parking, payment processing, and terminal outcomes, as illustrated in Figure 9. Correct coordination depends on the Booking, Ticket, Payment, and Parking_slot records remaining consistent throughout the workflow.

*Figure 9. Parking session and ticket lifecycle state machine.*

Transitions are triggered by QR validation, check-in, exit scanning, fee calculation, payment confirmation or failure, refund requests or cancellation, and authorized staff actions. The composite states and guard conditions map the session lifecycle from vehicle arrival to ticket closure.

---

## 6. Conclusion and Future Work
SmartParking shows that a well-structured Java web application can replace manual parking management processes in a production facility environment without requiring purpose-built hardware beyond a standard server and a SQL Server database instance. The system manages the full operational life cycle within a coherent four-role access model that mirrors actual facility staffing.

Several natural directions exist for extending the system. The check-in flow currently relies on staff to observe and enter the vehicle plate; integrating automated license plate recognition using computer vision models such as those described in [3], [4] would accelerate check-in throughput and eliminate manual transcription errors. Equipping slots with IoT occupancy sensors [2], [5] would allow the system's slot status display to reflect physical ground truth independently of staff actions, reducing the risk of status drift from missed check-ins. On the commercial side, real-time demand-based dynamic pricing (adjusting rates up or down based on current occupancy across zones) is a direct extension of the existing pricing rule architecture.

---

## References
- [1] A. A. Elsonbaty and M. Shams, "The Smart Parking Management System," arXiv:2009.13443, 2020. [Online]. Available: https://arxiv.org/abs/2009.13443
- [2] A. Al Mamun et al., "IoT-Enabled Smart Car Parking System through Integrated Sensors and Mobile Applications," arXiv:2412.10774, 2024. [Online]. Available: https://arxiv.org/abs/2412.10774
- [3] G. P. C. P. da Luz et al., "Smart Parking with Pixel-Wise ROI Selection for Vehicle Detection Using YOLOv8, YOLOv9, YOLOv10, and YOLOv11," arXiv:2412.01983, 2024. [Online]. Available: https://arxiv.org/abs/2412.01983
- [4] G. P. C. P. da Luz et al., "Spot-Wise Smart Parking: An Edge-Enabled Architecture with YOLOv11 and Digital Twin Integration," arXiv:2602.01754, 2026. [Online]. Available: https://arxiv.org/abs/2602.01754
- [5] A. Wahab and P. Maguire, "Smart Parking: IoT and Blockchain," arXiv:1912.01697, 2019. [Online]. Available: https://arxiv.org/abs/1912.01697

---

## 7. Code Mapping Reference

This section maps the architectural and operational concepts described above to their respective implementations in the SmartParking source code.

### 7.1. Controllers and API Endpoints
- **Advance Booking & Cancellation (Section 3.1, 5.3):**
  - `src/java/controller/BookingAPIController.java`: Handles public booking submission, customer self-cancellation (`/api/v1/bookings/customer-cancel`), and staff actions.
  - `src/java/controller/PaymentController.java`: Handles VNPay callback and validation (`handleReturn` method) described in Section 5.2.
- **Check-In & Check-Out (Section 3.2, 3.3):**
  - `src/java/controller/TicketQRController.java`: Processes QR scans for both check-in and check-out flows, computing overstay penalties.
- **Real-Time Map Updates (Section 4.5):**
  - `src/java/websocket/SlotSocket.java` (or similar WebSocket endpoint): WebSocket server handling real-time status broadcasts (`/ws/slots`).

### 7.2. Core Services and Utilities
- **Time-Window Availability Logic (Section 5.1):**
  - `src/java/dao/BookingJpaController.java`: Contains queries enforcing the `NOT EXISTS` time-window overlap logic.
- **Booking Expiration Background Task (Section 5.3):**
  - `src/java/controller/BookingExpirationScheduler.java`: Implements `ServletContextListener` and uses `ScheduledExecutorService` to poll every 60 seconds and expire no-show bookings.
- **QR Code Generation (Section 4.5):**
  - `src/java/utils/QrCodePng.java`: Self-contained server-side QR image renderer.
- **Email Notifications (Section 5.3):**
  - `src/java/utils/GmailNotifier.java` / `EmailService.java`: Formats and dispatches transactional emails via SMTP.
- **VNPay Integration (Section 5.2):**
  - `src/java/utils/VNPayService.java`: Computes HMAC-SHA512 signatures and URL-encodes parameters.

### 7.3. Architecture and Data Access
- **Persistence Layer (Section 4.5):**
  - `src/java/utils/JpaFactory.java`: Singleton that initializes the EclipseLink `EntityManagerFactory` and vends DAO instances.
- **Authentication & Role Control (Section 2, 4.5):**
  - `src/java/utils/SessionManager.java`: Manages in-memory token registry and TTL.
  - `src/java/filter/ApiAuthFilter.java`: Intercepts API requests, verifies Bearer tokens, and enforces role-based access.

### 7.4. Frontend Components
- **QR Scanning (Section 4.5):**
  - `SmartParking/src/components/QrScanner.tsx`: Client-side wrapper utilizing the `html5-qrcode` library for processing camera frames.
- **Customer Self-Cancellation (Section 2.4, 5.3):**
  - `SmartParking/src/pages/CancelBookingPage.tsx`: Dedicated UI for customers to cancel active reservations.
