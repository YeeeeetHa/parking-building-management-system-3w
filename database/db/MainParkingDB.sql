USE [master];
GO
IF DB_ID(N'MainParkingDB') IS NOT NULL
BEGIN
    ALTER DATABASE [MainParkingDB] SET SINGLE_USER WITH ROLLBACK IMMEDIATE;
    DROP DATABASE [MainParkingDB];
END
GO
CREATE DATABASE [MainParkingDB];
GO
ALTER DATABASE [MainParkingDB] SET COMPATIBILITY_LEVEL = 150;
GO
USE [MainParkingDB];
GO
SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
GO

-- =====================================================================
-- DOMAIN 1: FACILITY & SPATIAL TOPOLOGY (4 Tables)
-- =====================================================================

CREATE TABLE dbo.building (
    building_id TINYINT IDENTITY(1,1) NOT NULL,
    code        VARCHAR(20)   NOT NULL,
    name        NVARCHAR(150) NOT NULL,
    address     NVARCHAR(300) NULL,
    status      VARCHAR(15)   NOT NULL CONSTRAINT DF_building_status DEFAULT ('ACTIVE'),
    created_at  DATETIME2(0)  NOT NULL CONSTRAINT DF_building_created_at DEFAULT (SYSDATETIME()),
    CONSTRAINT PK_building        PRIMARY KEY CLUSTERED (building_id),
    CONSTRAINT UQ_building_code   UNIQUE NONCLUSTERED (code),
    CONSTRAINT CK_building_status CHECK (status IN ('ACTIVE', 'INACTIVE', 'MAINTENANCE'))
);
GO

CREATE TABLE dbo.floor (
    floor_id    SMALLINT IDENTITY(1,1) NOT NULL,
    building_id TINYINT       NOT NULL,
    floor_code  VARCHAR(30)   NOT NULL,
    name        NVARCHAR(120) NULL,
    description NVARCHAR(500) NULL,
    status      VARCHAR(15)   NOT NULL CONSTRAINT DF_floor_status DEFAULT ('ACTIVE'),
    created_at  DATETIME2(0)  NOT NULL CONSTRAINT DF_floor_created_at DEFAULT (SYSDATETIME()),
    CONSTRAINT PK_floor          PRIMARY KEY CLUSTERED (floor_id),
    CONSTRAINT UQ_floor_code     UNIQUE NONCLUSTERED (floor_code),
    CONSTRAINT FK_floor_building FOREIGN KEY (building_id) REFERENCES dbo.building(building_id),
    CONSTRAINT CK_floor_status   CHECK (status IN ('ACTIVE', 'INACTIVE', 'MAINTENANCE'))
);
CREATE INDEX IX_floor_building ON dbo.floor(building_id);
GO

CREATE TABLE dbo.vehicle_type (
    vehicle_type_id TINYINT IDENTITY(1,1) NOT NULL,
    type_name       NVARCHAR(50)  NOT NULL,
    description     NVARCHAR(255) NULL,
    is_active       BIT           NOT NULL CONSTRAINT DF_vehicle_type_active DEFAULT (1),
    created_at      DATETIME2(0)  NOT NULL CONSTRAINT DF_vehicle_type_created_at DEFAULT (SYSDATETIME()),
    CONSTRAINT PK_vehicle_type      PRIMARY KEY CLUSTERED (vehicle_type_id),
    CONSTRAINT UQ_vehicle_type_name UNIQUE NONCLUSTERED (type_name)
);
GO

CREATE TABLE dbo.parking_area (
    area_id         SMALLINT IDENTITY(1,1) NOT NULL,
    floor_id        SMALLINT      NOT NULL,
    vehicle_type_id TINYINT       NULL, -- NULL = mixed/hybrid area
    area_code       VARCHAR(30)   NOT NULL,
    description     NVARCHAR(255) NULL,
    map_layout      VARCHAR(30)   NOT NULL CONSTRAINT DF_parking_area_layout DEFAULT ('STANDARD_CAR'),
    status          VARCHAR(15)   NOT NULL CONSTRAINT DF_parking_area_status DEFAULT ('ACTIVE'),
    created_at      DATETIME2(0)  NOT NULL CONSTRAINT DF_parking_area_created_at DEFAULT (SYSDATETIME()),
    CONSTRAINT PK_parking_area              PRIMARY KEY CLUSTERED (area_id),
    CONSTRAINT UQ_parking_area_floor_code   UNIQUE NONCLUSTERED (floor_id, area_code),
    CONSTRAINT FK_parking_area_floor        FOREIGN KEY (floor_id)        REFERENCES dbo.floor(floor_id),
    CONSTRAINT FK_parking_area_vehicle_type FOREIGN KEY (vehicle_type_id) REFERENCES dbo.vehicle_type(vehicle_type_id),
    CONSTRAINT CK_parking_area_status       CHECK (status IN ('ACTIVE', 'INACTIVE', 'MAINTENANCE'))
);
GO

CREATE TABLE dbo.parking_slot (
    slot_id         INT IDENTITY(1,1) NOT NULL,
    area_id         SMALLINT     NOT NULL,
    vehicle_type_id TINYINT      NULL, -- Optional override for hybrid areas; otherwise derived from parking_area
    slot_code       VARCHAR(30)  NOT NULL,
    status          VARCHAR(15)  NOT NULL CONSTRAINT DF_parking_slot_status DEFAULT ('EMPTY'),
    created_at      DATETIME2(0) NOT NULL CONSTRAINT DF_parking_slot_created_at DEFAULT (SYSDATETIME()),
    CONSTRAINT PK_parking_slot              PRIMARY KEY CLUSTERED (slot_id),
    CONSTRAINT UQ_parking_slot_area_code    UNIQUE NONCLUSTERED (area_id, slot_code),
    CONSTRAINT FK_parking_slot_area         FOREIGN KEY (area_id)         REFERENCES dbo.parking_area(area_id),
    CONSTRAINT FK_parking_slot_vehicle_type FOREIGN KEY (vehicle_type_id) REFERENCES dbo.vehicle_type(vehicle_type_id),
    CONSTRAINT CK_parking_slot_status       CHECK (status IN ('EMPTY', 'OCCUPIED', 'MAINTENANCE', 'DISABLED'))
);
CREATE INDEX IX_parking_slot_status ON dbo.parking_slot(area_id, status) INCLUDE (vehicle_type_id);
GO

-- =====================================================================
-- DOMAIN 2: IDENTITY, FLEET & WORKFORCE (7 Tables; vehicle_type above)
-- =====================================================================

CREATE TABLE dbo.customer (
    customer_id     INT IDENTITY(1,1) NOT NULL,
    account_type    VARCHAR(12)   NOT NULL CONSTRAINT DF_customer_type DEFAULT ('REGISTERED'),
    name            NVARCHAR(100) NOT NULL,
    email           VARCHAR(100)  NULL,
    password_hash   VARCHAR(255)  NULL,
    identity_card   VARCHAR(20)   NULL,
    address         NVARCHAR(255) NULL,
    status          VARCHAR(15)   NOT NULL CONSTRAINT DF_customer_status DEFAULT ('ACTIVE'),
    failed_attempts TINYINT       NOT NULL CONSTRAINT DF_customer_failed DEFAULT (0),
    locked_until    DATETIME2(0)  NULL,
    created_at      DATETIME2(0)  NOT NULL CONSTRAINT DF_customer_created_at DEFAULT (SYSDATETIME()),
    CONSTRAINT PK_customer        PRIMARY KEY CLUSTERED (customer_id),
    CONSTRAINT CK_customer_type   CHECK (account_type IN ('REGISTERED', 'GUEST')),
    CONSTRAINT CK_customer_auth   CHECK ((account_type = 'REGISTERED' AND email IS NOT NULL AND password_hash IS NOT NULL)
                                      OR (account_type = 'GUEST')),
    CONSTRAINT CK_customer_email  CHECK (email IS NULL OR email = LOWER(LTRIM(RTRIM(email)))),
    CONSTRAINT CK_customer_status CHECK (status IN ('ACTIVE', 'LOCKED', 'SUSPENDED'))
);
CREATE UNIQUE NONCLUSTERED INDEX UQ_customer_email
    ON dbo.customer(email) WHERE email IS NOT NULL;
CREATE UNIQUE NONCLUSTERED INDEX UQ_customer_identity_card
    ON dbo.customer(identity_card) WHERE identity_card IS NOT NULL AND identity_card <> '';
GO

CREATE TABLE dbo.vehicle (
    vehicle_id        INT IDENTITY(1,1) NOT NULL,
    customer_id       INT          NULL,
    vehicle_type_id   TINYINT      NOT NULL,
    license_plate     VARCHAR(20)  NOT NULL,
    model             NVARCHAR(50) NULL,
    color             NVARCHAR(30) NULL,
    registration_card VARCHAR(255) NULL,
    created_at        DATETIME2(0) NOT NULL CONSTRAINT DF_vehicle_created_at DEFAULT (SYSDATETIME()),
    CONSTRAINT PK_vehicle              PRIMARY KEY CLUSTERED (vehicle_id),
    CONSTRAINT UQ_vehicle_plate        UNIQUE NONCLUSTERED (license_plate),
    CONSTRAINT FK_vehicle_customer     FOREIGN KEY (customer_id)     REFERENCES dbo.customer(customer_id),
    CONSTRAINT FK_vehicle_vehicle_type FOREIGN KEY (vehicle_type_id) REFERENCES dbo.vehicle_type(vehicle_type_id),
    CONSTRAINT CK_vehicle_plate_norm   CHECK (license_plate = UPPER(LTRIM(RTRIM(license_plate))))
);
CREATE INDEX IX_vehicle_customer ON dbo.vehicle(customer_id) WHERE customer_id IS NOT NULL;
GO

CREATE TABLE dbo.vehicle_ownership_history (
    history_id      INT IDENTITY(1,1) NOT NULL,
    vehicle_id      INT           NOT NULL,
    old_customer_id INT           NULL,
    new_customer_id INT           NULL,
    changed_at      DATETIME2(0)  NOT NULL CONSTRAINT DF_voh_changed_at DEFAULT (SYSDATETIME()),
    notes           NVARCHAR(300) NULL,
    CONSTRAINT PK_vehicle_ownership_history PRIMARY KEY CLUSTERED (history_id),
    CONSTRAINT FK_voh_vehicle               FOREIGN KEY (vehicle_id)      REFERENCES dbo.vehicle(vehicle_id),
    CONSTRAINT FK_voh_old_customer          FOREIGN KEY (old_customer_id) REFERENCES dbo.customer(customer_id),
    CONSTRAINT FK_voh_new_customer          FOREIGN KEY (new_customer_id) REFERENCES dbo.customer(customer_id)
);
CREATE INDEX IX_voh_vehicle ON dbo.vehicle_ownership_history(vehicle_id, changed_at DESC);
GO

CREATE TABLE dbo.staff (
    staff_id        SMALLINT IDENTITY(1,1) NOT NULL,
    name            NVARCHAR(100) NOT NULL,
    phone           VARCHAR(15)   NULL,
    email           VARCHAR(100)  NOT NULL,
    role            VARCHAR(15)   NOT NULL,
    password_hash   VARCHAR(255)  NOT NULL,
    profile_picture VARCHAR(255)  NULL,
    description     NVARCHAR(500) NULL,
    status          VARCHAR(15)   NOT NULL CONSTRAINT DF_staff_status DEFAULT ('ACTIVE'),
    failed_attempts TINYINT       NOT NULL CONSTRAINT DF_staff_failed DEFAULT (0),
    locked_until    DATETIME2(0)  NULL,
    created_at      DATETIME2(0)  NOT NULL CONSTRAINT DF_staff_created_at DEFAULT (SYSDATETIME()),
    CONSTRAINT PK_staff        PRIMARY KEY CLUSTERED (staff_id),
    CONSTRAINT UQ_staff_email  UNIQUE NONCLUSTERED (email),
    CONSTRAINT CK_staff_email  CHECK (email = LOWER(LTRIM(RTRIM(email)))),
    CONSTRAINT CK_staff_role   CHECK (role IN ('ADMIN', 'MANAGER', 'STAFF', 'ATTENDANT')),
    CONSTRAINT CK_staff_status CHECK (status IN ('ACTIVE', 'INACTIVE', 'LOCKED'))
);
GO

CREATE TABLE dbo.shift_template (
    shift_template_id TINYINT IDENTITY(1,1) NOT NULL,
    name              NVARCHAR(50) NOT NULL,
    start_time        TIME(0)      NOT NULL,
    end_time          TIME(0)      NOT NULL,
    crosses_midnight  AS (CAST(CASE WHEN end_time <= start_time THEN 1 ELSE 0 END AS BIT)), -- Virtual (0 B)
    sort_order        TINYINT      NOT NULL CONSTRAINT DF_shift_template_order DEFAULT (0),
    is_active         BIT          NOT NULL CONSTRAINT DF_shift_template_active DEFAULT (1),
    created_at        DATETIME2(0) NOT NULL CONSTRAINT DF_shift_template_created_at DEFAULT (SYSDATETIME()),
    updated_at        DATETIME2(0) NOT NULL CONSTRAINT DF_shift_template_updated_at DEFAULT (SYSDATETIME()),
    CONSTRAINT PK_shift_template PRIMARY KEY CLUSTERED (shift_template_id)
);
CREATE UNIQUE NONCLUSTERED INDEX UQ_shift_template_active_name
    ON dbo.shift_template(name) WHERE is_active = 1;
GO

CREATE TABLE dbo.staff_assignment (
    assignment_id        INT IDENTITY(1,1) NOT NULL,
    staff_id             SMALLINT      NOT NULL,
    assigned_by_staff_id SMALLINT      NOT NULL,
    -- Exclusive-arc spatial target: exactly one must be NOT NULL
    building_id          TINYINT       NULL,
    floor_id             SMALLINT      NULL,
    area_id              SMALLINT      NULL,
    shift_template_id    TINYINT       NULL,
    duty_type            VARCHAR(10)   NOT NULL CONSTRAINT DF_sa_duty_type DEFAULT ('BOTH'),
    start_at             DATETIME2(0)  NOT NULL,
    end_at               DATETIME2(0)  NOT NULL,
    status               VARCHAR(15)   NOT NULL CONSTRAINT DF_sa_status DEFAULT ('SCHEDULED'),
    note                 NVARCHAR(300) NULL,
    created_at           DATETIME2(0)  NOT NULL CONSTRAINT DF_sa_created_at DEFAULT (SYSDATETIME()),
    updated_at           DATETIME2(0)  NOT NULL CONSTRAINT DF_sa_updated_at DEFAULT (SYSDATETIME()),
    CONSTRAINT PK_staff_assignment        PRIMARY KEY CLUSTERED (assignment_id),
    CONSTRAINT FK_sa_staff                FOREIGN KEY (staff_id)             REFERENCES dbo.staff(staff_id),
    CONSTRAINT FK_sa_assigned_by          FOREIGN KEY (assigned_by_staff_id) REFERENCES dbo.staff(staff_id),
    CONSTRAINT FK_sa_building             FOREIGN KEY (building_id)          REFERENCES dbo.building(building_id),
    CONSTRAINT FK_sa_floor                FOREIGN KEY (floor_id)             REFERENCES dbo.floor(floor_id),
    CONSTRAINT FK_sa_area                 FOREIGN KEY (area_id)              REFERENCES dbo.parking_area(area_id),
    CONSTRAINT FK_sa_shift_template       FOREIGN KEY (shift_template_id)    REFERENCES dbo.shift_template(shift_template_id),
    CONSTRAINT CK_sa_scope_exclusive      CHECK (
        (CASE WHEN building_id IS NOT NULL THEN 1 ELSE 0 END) +
        (CASE WHEN floor_id    IS NOT NULL THEN 1 ELSE 0 END) +
        (CASE WHEN area_id     IS NOT NULL THEN 1 ELSE 0 END) = 1
    ),
    CONSTRAINT CK_sa_time_range           CHECK (end_at > start_at),
    CONSTRAINT CK_sa_duty_type            CHECK (duty_type IN ('ENTRY', 'EXIT', 'BOTH')),
    CONSTRAINT CK_sa_status               CHECK (status IN ('SCHEDULED', 'ACTIVE', 'COMPLETED', 'CANCELLED'))
);
CREATE INDEX IX_sa_staff_time ON dbo.staff_assignment(staff_id, start_at, end_at);
CREATE INDEX IX_sa_status_start ON dbo.staff_assignment(status, start_at);
GO

-- =====================================================================
-- DOMAIN 3: RESERVATIONS, SESSIONS & GATE OPERATIONS (6 Tables)
-- =====================================================================

CREATE TABLE dbo.slot_hold (
    slot_hold_id   INT IDENTITY(1,1) NOT NULL,
    slot_id        INT           NOT NULL,
    hold_token     VARCHAR(64)   NOT NULL,
    arrival_time   DATETIME2(0)  NOT NULL,
    departure_time DATETIME2(0)  NOT NULL,
    hold_until     DATETIME2(0)  NOT NULL,
    status         VARCHAR(15)   NOT NULL CONSTRAINT DF_slot_hold_status DEFAULT ('ACTIVE'),
    release_reason NVARCHAR(200) NULL,
    created_at     DATETIME2(0)  NOT NULL CONSTRAINT DF_slot_hold_created_at DEFAULT (SYSDATETIME()),
    CONSTRAINT PK_slot_hold        PRIMARY KEY CLUSTERED (slot_hold_id),
    CONSTRAINT UQ_slot_hold_token  UNIQUE NONCLUSTERED (hold_token),
    CONSTRAINT FK_slot_hold_slot   FOREIGN KEY (slot_id) REFERENCES dbo.parking_slot(slot_id),
    CONSTRAINT CK_slot_hold_window CHECK (departure_time > arrival_time),
    CONSTRAINT CK_slot_hold_status CHECK (status IN ('ACTIVE', 'CONVERTED', 'EXPIRED', 'RELEASED'))
);
CREATE INDEX IX_slot_hold_active_window ON dbo.slot_hold(slot_id, status, hold_until) INCLUDE (arrival_time, departure_time);
GO

CREATE TABLE dbo.booking (
    booking_id          INT IDENTITY(1,1) NOT NULL,
    customer_id         INT           NOT NULL,
    vehicle_id          INT           NOT NULL,
    slot_id             INT           NOT NULL,
    source_type         VARCHAR(12)   NOT NULL CONSTRAINT DF_booking_source DEFAULT ('CUSTOMER'),
    created_by_staff_id SMALLINT      NULL,
    rescheduled_from_id INT           NULL,
    idempotency_key     VARCHAR(100)  NULL,
    target_time         DATETIME2(0)  NOT NULL,
    departure_time      DATETIME2(0)  NULL,
    status              VARCHAR(20)   NOT NULL CONSTRAINT DF_booking_status DEFAULT ('ACTIVE'),
    cancellation_reason NVARCHAR(500) NULL,
    edit_reason         NVARCHAR(500) NULL,
    created_at          DATETIME2(0)  NOT NULL CONSTRAINT DF_booking_created_at DEFAULT (SYSDATETIME()),
    CONSTRAINT PK_booking                  PRIMARY KEY CLUSTERED (booking_id),
    CONSTRAINT FK_booking_customer         FOREIGN KEY (customer_id)         REFERENCES dbo.customer(customer_id),
    CONSTRAINT FK_booking_vehicle          FOREIGN KEY (vehicle_id)          REFERENCES dbo.vehicle(vehicle_id),
    CONSTRAINT FK_booking_slot             FOREIGN KEY (slot_id)             REFERENCES dbo.parking_slot(slot_id),
    CONSTRAINT FK_booking_staff            FOREIGN KEY (created_by_staff_id) REFERENCES dbo.staff(staff_id),
    CONSTRAINT FK_booking_rescheduled_from FOREIGN KEY (rescheduled_from_id) REFERENCES dbo.booking(booking_id),
    CONSTRAINT CK_booking_source           CHECK (source_type IN ('CUSTOMER', 'STAFF', 'WALK_IN')),
    CONSTRAINT CK_booking_status           CHECK (status IN ('PENDING_PAYMENT', 'PENDING_APPROVAL', 'NEEDS_REVIEW', 'ACTIVE', 'CHECKED_IN', 'COMPLETED', 'CANCELLED', 'NO_SHOW', 'RESCHEDULED')),
    CONSTRAINT CK_booking_window           CHECK (departure_time IS NULL OR departure_time > target_time)
);
CREATE UNIQUE NONCLUSTERED INDEX UQ_booking_idempotency
    ON dbo.booking(idempotency_key) WHERE idempotency_key IS NOT NULL;
CREATE INDEX IX_booking_slot_status_target
    ON dbo.booking(slot_id, status, target_time) INCLUDE (departure_time);
CREATE INDEX IX_booking_customer ON dbo.booking(customer_id, created_at DESC);
GO

-- =====================================================================
-- DOMAIN 4: MONTHLY PASSES (3 Tables — placed before Ticket for FK order)
-- =====================================================================

CREATE TABLE dbo.monthly_pass_plan (
    plan_id         SMALLINT IDENTITY(1,1) NOT NULL,
    plan_name       NVARCHAR(100) NOT NULL,
    vehicle_type_id TINYINT       NOT NULL,
    area_id         SMALLINT      NULL, -- NULL = valid across all eligible building areas
    monthly_price   DECIMAL(9,0)  NOT NULL,
    description     NVARCHAR(500) NULL,
    is_active       BIT           NOT NULL CONSTRAINT DF_mpp_active DEFAULT (1),
    created_at      DATETIME2(0)  NOT NULL CONSTRAINT DF_mpp_created_at DEFAULT (SYSDATETIME()),
    CONSTRAINT PK_monthly_pass_plan     PRIMARY KEY CLUSTERED (plan_id),
    CONSTRAINT FK_mpp_vehicle_type      FOREIGN KEY (vehicle_type_id) REFERENCES dbo.vehicle_type(vehicle_type_id),
    CONSTRAINT FK_mpp_area              FOREIGN KEY (area_id)         REFERENCES dbo.parking_area(area_id),
    CONSTRAINT CK_mpp_price             CHECK (monthly_price > 0)
);
GO

CREATE TABLE dbo.monthly_pass (
    pass_id                 INT IDENTITY(1,1) NOT NULL,
    pass_code               VARCHAR(30)   NOT NULL,
    customer_id             INT           NOT NULL,
    vehicle_id              INT           NOT NULL,
    plan_id                 SMALLINT      NOT NULL,
    start_date              DATE          NOT NULL,
    end_date                DATE          NOT NULL,
    status                  VARCHAR(20)   NOT NULL CONSTRAINT DF_mp_status DEFAULT ('ACTIVE'),
    deactivation_reason     NVARCHAR(500) NULL,
    deactivated_by_staff_id SMALLINT      NULL,
    created_at              DATETIME2(0)  NOT NULL CONSTRAINT DF_mp_created_at DEFAULT (SYSDATETIME()),
    CONSTRAINT PK_monthly_pass           PRIMARY KEY CLUSTERED (pass_id),
    CONSTRAINT UQ_monthly_pass_code      UNIQUE NONCLUSTERED (pass_code),
    CONSTRAINT FK_mp_customer            FOREIGN KEY (customer_id)             REFERENCES dbo.customer(customer_id),
    CONSTRAINT FK_mp_vehicle             FOREIGN KEY (vehicle_id)              REFERENCES dbo.vehicle(vehicle_id),
    CONSTRAINT FK_mp_plan                FOREIGN KEY (plan_id)                 REFERENCES dbo.monthly_pass_plan(plan_id),
    CONSTRAINT FK_mp_deactivated_staff   FOREIGN KEY (deactivated_by_staff_id) REFERENCES dbo.staff(staff_id),
    CONSTRAINT CK_mp_dates               CHECK (end_date >= start_date),
    CONSTRAINT CK_mp_status              CHECK (status IN ('ACTIVE', 'EXPIRED', 'PENDING_PAYMENT', 'CANCELLED', 'SUSPENDED', 'PENDING_APPROVAL'))
);
CREATE UNIQUE NONCLUSTERED INDEX UQ_monthly_pass_live_vehicle
    ON dbo.monthly_pass(vehicle_id) WHERE status IN ('ACTIVE', 'SUSPENDED', 'PENDING_PAYMENT');
CREATE INDEX IX_monthly_pass_customer ON dbo.monthly_pass(customer_id);
CREATE INDEX IX_monthly_pass_status_end ON dbo.monthly_pass(status, end_date);
GO

CREATE TABLE dbo.monthly_pass_renewal (
    renewal_id        INT IDENTITY(1,1) NOT NULL,
    pass_id           INT          NOT NULL,
    previous_end_date DATE         NULL, -- NULL for Term 1 (initial purchase)
    new_end_date      DATE         NOT NULL,
    price_snapshot    DECIMAL(9,0) NOT NULL,
    created_at        DATETIME2(0) NOT NULL CONSTRAINT DF_mpr_created_at DEFAULT (SYSDATETIME()),
    CONSTRAINT PK_monthly_pass_renewal PRIMARY KEY CLUSTERED (renewal_id),
    CONSTRAINT FK_mpr_pass             FOREIGN KEY (pass_id) REFERENCES dbo.monthly_pass(pass_id),
    CONSTRAINT CK_mpr_dates            CHECK (previous_end_date IS NULL OR new_end_date > previous_end_date),
    CONSTRAINT CK_mpr_price            CHECK (price_snapshot >= 0)
);
CREATE INDEX IX_mpr_pass ON dbo.monthly_pass_renewal(pass_id, created_at);
GO

-- =====================================================================
-- DOMAIN 3 (continued): TICKET, QR CARDS & GATE LOGS
-- =====================================================================

CREATE TABLE dbo.ticket (
    ticket_id             INT IDENTITY(1,1) NOT NULL,
    booking_id            INT           NULL,
    vehicle_id            INT           NOT NULL,
    monthly_pass_id       INT           NULL,
    ticket_type           VARCHAR(15)   NOT NULL CONSTRAINT DF_ticket_type DEFAULT ('BOOKING'),
    ticket_code           VARCHAR(20)   NULL,
    qr_code               VARCHAR(255)  NULL,
    guest_claim_token     VARCHAR(128)  NULL,
    entry_time            DATETIME2(0)  NULL,
    expected_check_out_at DATETIME2(0)  NULL,
    check_out_time        DATETIME2(0)  NULL,
    check_in_by_staff_id  SMALLINT      NULL,
    check_out_by_staff_id SMALLINT      NULL,
    entry_image_url       VARCHAR(255)  NULL,
    face_image_path       VARCHAR(255)  NULL,
    status                VARCHAR(20)   NOT NULL CONSTRAINT DF_ticket_status DEFAULT ('ACTIVE'),
    note                  NVARCHAR(500) NULL,
    CONSTRAINT PK_ticket            PRIMARY KEY CLUSTERED (ticket_id),
    CONSTRAINT FK_ticket_booking    FOREIGN KEY (booking_id)            REFERENCES dbo.booking(booking_id),
    CONSTRAINT FK_ticket_vehicle    FOREIGN KEY (vehicle_id)            REFERENCES dbo.vehicle(vehicle_id),
    CONSTRAINT FK_ticket_pass       FOREIGN KEY (monthly_pass_id)       REFERENCES dbo.monthly_pass(pass_id),
    CONSTRAINT FK_ticket_in_staff   FOREIGN KEY (check_in_by_staff_id)  REFERENCES dbo.staff(staff_id),
    CONSTRAINT FK_ticket_out_staff  FOREIGN KEY (check_out_by_staff_id) REFERENCES dbo.staff(staff_id),
    CONSTRAINT CK_ticket_type       CHECK (ticket_type IN ('BOOKING', 'WALK_IN', 'MONTHLY_PASS')),
    CONSTRAINT CK_ticket_status     CHECK (status IN ('ACTIVE', 'CHECKED_IN', 'CHECKED_OUT', 'CANCELLED', 'LOST_CARD')),
    CONSTRAINT CK_ticket_type_links CHECK (
        (ticket_type = 'BOOKING'      AND booking_id IS NOT NULL) OR
        (ticket_type = 'MONTHLY_PASS' AND monthly_pass_id IS NOT NULL) OR
        (ticket_type = 'WALK_IN')
    )
);
CREATE UNIQUE NONCLUSTERED INDEX UQ_ticket_booking ON dbo.ticket(booking_id) WHERE booking_id IS NOT NULL;
CREATE UNIQUE NONCLUSTERED INDEX UQ_ticket_code    ON dbo.ticket(ticket_code) WHERE ticket_code IS NOT NULL;
CREATE UNIQUE NONCLUSTERED INDEX UQ_ticket_qr_code ON dbo.ticket(qr_code) WHERE qr_code IS NOT NULL;
CREATE INDEX IX_ticket_vehicle_status ON dbo.ticket(vehicle_id, status);
GO

CREATE TABLE dbo.qr_card (
    card_id    SMALLINT IDENTITY(1,1) NOT NULL,
    card_code  VARCHAR(40)  NOT NULL,
    qr_token   VARCHAR(128) NOT NULL,
    status     VARCHAR(15)  NOT NULL CONSTRAINT DF_qr_card_status DEFAULT ('AVAILABLE'),
    created_at DATETIME2(0) NOT NULL CONSTRAINT DF_qr_card_created_at DEFAULT (SYSDATETIME()),
    updated_at DATETIME2(0) NOT NULL CONSTRAINT DF_qr_card_updated_at DEFAULT (SYSDATETIME()),
    CONSTRAINT PK_qr_card        PRIMARY KEY CLUSTERED (card_id),
    CONSTRAINT UQ_qr_card_code   UNIQUE NONCLUSTERED (card_code),
    CONSTRAINT UQ_qr_card_token  UNIQUE NONCLUSTERED (qr_token),
    CONSTRAINT CK_qr_card_status CHECK (status IN ('AVAILABLE', 'IN_USE', 'LOST', 'DISABLED'))
);
GO

CREATE TABLE dbo.qr_card_session (
    session_id           INT IDENTITY(1,1) NOT NULL,
    card_id              SMALLINT     NOT NULL,
    ticket_id            INT          NOT NULL,
    assigned_by_staff_id SMALLINT     NOT NULL,
    assigned_at          DATETIME2(0) NOT NULL CONSTRAINT DF_qcs_assigned_at DEFAULT (SYSDATETIME()),
    returned_by_staff_id SMALLINT     NULL,
    returned_at          DATETIME2(0) NULL,
    status               VARCHAR(15)  NOT NULL CONSTRAINT DF_qcs_status DEFAULT ('ACTIVE'),
    CONSTRAINT PK_qr_card_session     PRIMARY KEY CLUSTERED (session_id),
    CONSTRAINT FK_qcs_card            FOREIGN KEY (card_id)              REFERENCES dbo.qr_card(card_id),
    CONSTRAINT FK_qcs_ticket          FOREIGN KEY (ticket_id)            REFERENCES dbo.ticket(ticket_id),
    CONSTRAINT FK_qcs_assigned_staff  FOREIGN KEY (assigned_by_staff_id) REFERENCES dbo.staff(staff_id),
    CONSTRAINT FK_qcs_returned_staff  FOREIGN KEY (returned_by_staff_id) REFERENCES dbo.staff(staff_id),
    CONSTRAINT CK_qcs_status          CHECK (status IN ('ACTIVE', 'RETURNED', 'LOST'))
);
CREATE UNIQUE NONCLUSTERED INDEX UQ_qcs_active_card   ON dbo.qr_card_session(card_id)   WHERE status = 'ACTIVE';
CREATE UNIQUE NONCLUSTERED INDEX UQ_qcs_active_ticket ON dbo.qr_card_session(ticket_id) WHERE status = 'ACTIVE';
CREATE INDEX IX_qcs_ticket ON dbo.qr_card_session(ticket_id);
GO

CREATE TABLE dbo.parking_log (
    log_id      INT IDENTITY(1,1) NOT NULL,
    ticket_id   INT           NOT NULL,
    staff_id    SMALLINT      NOT NULL,
    action      VARCHAR(20)   NOT NULL,
    action_time DATETIME2(0)  NOT NULL CONSTRAINT DF_parking_log_time DEFAULT (SYSDATETIME()),
    camera_id   VARCHAR(50)   NULL,
    note        NVARCHAR(500) NULL,
    CONSTRAINT PK_parking_log        PRIMARY KEY CLUSTERED (log_id),
    CONSTRAINT FK_parking_log_ticket FOREIGN KEY (ticket_id) REFERENCES dbo.ticket(ticket_id),
    CONSTRAINT FK_parking_log_staff  FOREIGN KEY (staff_id)  REFERENCES dbo.staff(staff_id)
);
CREATE INDEX IX_parking_log_ticket ON dbo.parking_log(ticket_id, action_time);
GO

-- =====================================================================
-- DOMAIN 5: PRICING, UNIFIED FINANCIAL LEDGER & DEBT (5 Tables)
-- =====================================================================

CREATE TABLE dbo.payment_method (
    payment_method_id TINYINT IDENTITY(1,1) NOT NULL,
    method_name       VARCHAR(30) NOT NULL,
    is_active         BIT         NOT NULL CONSTRAINT DF_payment_method_active DEFAULT (1),
    CONSTRAINT PK_payment_method      PRIMARY KEY CLUSTERED (payment_method_id),
    CONSTRAINT UQ_payment_method_name UNIQUE NONCLUSTERED (method_name)
);
GO

CREATE TABLE dbo.pricing_rule (
    rule_id          SMALLINT IDENTITY(1,1) NOT NULL,
    vehicle_type_id  TINYINT      NOT NULL,
    first_hour_price DECIMAL(9,0) NOT NULL,
    next_hour_price  DECIMAL(9,0) NOT NULL,
    max_daily_price  DECIMAL(9,0) NOT NULL,
    rounding_minutes SMALLINT     NOT NULL CONSTRAINT DF_pr_rounding DEFAULT (60),
    effective_from   DATE         NOT NULL,
    effective_to     DATE         NOT NULL,
    revision_no      SMALLINT     NOT NULL CONSTRAINT DF_pr_revision DEFAULT (1),
    replaces_rule_id SMALLINT     NULL,
    is_active        BIT          NOT NULL CONSTRAINT DF_pr_active DEFAULT (1),
    created_at       DATETIME2(0) NOT NULL CONSTRAINT DF_pr_created_at DEFAULT (SYSDATETIME()),
    CONSTRAINT PK_pricing_rule          PRIMARY KEY CLUSTERED (rule_id),
    CONSTRAINT FK_pr_vehicle_type       FOREIGN KEY (vehicle_type_id)  REFERENCES dbo.vehicle_type(vehicle_type_id),
    CONSTRAINT FK_pr_replaces           FOREIGN KEY (replaces_rule_id) REFERENCES dbo.pricing_rule(rule_id),
    CONSTRAINT CK_pr_validity           CHECK (revision_no > 0 AND effective_to >= effective_from),
    CONSTRAINT CK_pr_amounts            CHECK (first_hour_price >= 0 AND next_hour_price >= 0 AND max_daily_price >= 0 AND rounding_minutes > 0)
);
CREATE INDEX IX_pr_active_lookup ON dbo.pricing_rule(vehicle_type_id, is_active, effective_from, effective_to);
GO

CREATE TABLE dbo.overstay_debt (
    overstay_debt_id INT IDENTITY(1,1) NOT NULL,
    booking_id       INT          NULL,
    ticket_id        INT          NULL,
    overstay_minutes INT          NOT NULL,
    amount           DECIMAL(9,0) NOT NULL,
    due_at           DATETIME2(0) NOT NULL,
    status           VARCHAR(15)  NOT NULL CONSTRAINT DF_od_status DEFAULT ('PENDING'),
    created_at       DATETIME2(0) NOT NULL CONSTRAINT DF_od_created_at DEFAULT (SYSDATETIME()),
    paid_at          DATETIME2(0) NULL,
    CONSTRAINT PK_overstay_debt    PRIMARY KEY CLUSTERED (overstay_debt_id),
    CONSTRAINT FK_od_booking       FOREIGN KEY (booking_id) REFERENCES dbo.booking(booking_id),
    CONSTRAINT FK_od_ticket        FOREIGN KEY (ticket_id)  REFERENCES dbo.ticket(ticket_id),
    CONSTRAINT CK_od_anchor        CHECK ((booking_id IS NOT NULL AND ticket_id IS NULL) OR (booking_id IS NULL AND ticket_id IS NOT NULL)),
    CONSTRAINT CK_od_amounts       CHECK (amount > 0 AND overstay_minutes > 0),
    CONSTRAINT CK_od_status        CHECK (status IN ('PENDING', 'PAID', 'BLACKLISTED', 'CANCELLED'))
);
CREATE UNIQUE NONCLUSTERED INDEX UQ_od_booking ON dbo.overstay_debt(booking_id) WHERE booking_id IS NOT NULL;
CREATE UNIQUE NONCLUSTERED INDEX UQ_od_ticket  ON dbo.overstay_debt(ticket_id)  WHERE ticket_id IS NOT NULL;
CREATE INDEX IX_od_status_due ON dbo.overstay_debt(status, due_at);
GO

-- Operational_exception precedes Payment so Payment can optionally link authorizing exceptions.
CREATE TABLE dbo.operational_exception (
    exception_id        INT IDENTITY(1,1) NOT NULL,
    booking_id          INT            NULL,
    ticket_id           INT            NULL,
    payment_id          INT            NULL, -- Populated post-creation or via Payment.exception_id; kept nullable for pre-payment cases
    exception_category  VARCHAR(20)    NOT NULL CONSTRAINT DF_oe_category DEFAULT ('REFUND'),
    exception_type      VARCHAR(40)    NOT NULL,
    title               NVARCHAR(150)  NULL,
    description         NVARCHAR(1000) NULL,
    original_amount     DECIMAL(9,0)   NOT NULL CONSTRAINT DF_oe_orig_amt DEFAULT (0),
    refund_amount       DECIMAL(9,0)   NOT NULL CONSTRAINT DF_oe_ref_amt  DEFAULT (0),
    refund_reason       NVARCHAR(500)  NULL,
    priority            VARCHAR(10)    NOT NULL CONSTRAINT DF_oe_priority DEFAULT ('MEDIUM'),
    status              VARCHAR(20)    NOT NULL CONSTRAINT DF_oe_status   DEFAULT ('PENDING_REVIEW'),
    retry_count         TINYINT        NOT NULL CONSTRAINT DF_oe_retry    DEFAULT (0),
    staff_note          NVARCHAR(500)  NULL,
    created_by_staff_id SMALLINT       NULL,
    handled_by_staff_id SMALLINT       NULL,
    created_at          DATETIME2(0)   NOT NULL CONSTRAINT DF_oe_created_at DEFAULT (SYSDATETIME()),
    updated_at          DATETIME2(0)   NOT NULL CONSTRAINT DF_oe_updated_at DEFAULT (SYSDATETIME()),
    resolved_at         DATETIME2(0)   NULL,
    CONSTRAINT PK_operational_exception PRIMARY KEY CLUSTERED (exception_id),
    CONSTRAINT FK_oe_booking            FOREIGN KEY (booking_id)          REFERENCES dbo.booking(booking_id),
    CONSTRAINT FK_oe_ticket             FOREIGN KEY (ticket_id)           REFERENCES dbo.ticket(ticket_id),
    CONSTRAINT FK_oe_created_staff      FOREIGN KEY (created_by_staff_id) REFERENCES dbo.staff(staff_id),
    CONSTRAINT FK_oe_handled_staff      FOREIGN KEY (handled_by_staff_id) REFERENCES dbo.staff(staff_id),
    CONSTRAINT CK_oe_category           CHECK (exception_category IN ('REFUND', 'PARKING_EDGE', 'DAMAGE', 'OTHER')),
    CONSTRAINT CK_oe_priority           CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    CONSTRAINT CK_oe_status             CHECK (status IN ('PENDING_REVIEW', 'ACKNOWLEDGED', 'APPROVED', 'PROCESSING', 'ON_HOLD', 'ESCALATED', 'FAILED', 'MANUAL_REQUIRED', 'RESOLVED', 'REJECTED', 'CANCELLED'))
);
CREATE INDEX IX_oe_cat_status ON dbo.operational_exception(exception_category, status, priority, created_at DESC);
GO

CREATE TABLE dbo.payment (
    payment_id            INT IDENTITY(1,1) NOT NULL,
    -- Exclusive-arc transaction target (exactly ONE anchor is NOT NULL)
    booking_id            INT           NULL,
    ticket_id             INT           NULL,
    pass_renewal_id       INT           NULL,
    overstay_debt_id      INT           NULL,
    parent_payment_id     INT           NULL, -- Self-FK for REFUND or FINE_ADJUSTMENT against an original CHARGE
    exception_id          INT           NULL, -- Optional authorizing exception
    payment_method_id     TINYINT       NOT NULL,
    pricing_rule_id       SMALLINT      NULL,
    revenue_source        VARCHAR(20)   NOT NULL,
    transaction_type      VARCHAR(16)   NOT NULL CONSTRAINT DF_pay_txn_type DEFAULT ('CHARGE'),
    vnpay_txn_ref         VARCHAR(100)  NULL,
    base_fee              DECIMAL(9,0)  NOT NULL CONSTRAINT DF_pay_base DEFAULT (0),
    extra_hours_fee       DECIMAL(9,0)  NOT NULL CONSTRAINT DF_pay_extra DEFAULT (0),
    peak_surcharge        DECIMAL(9,0)  NOT NULL CONSTRAINT DF_pay_peak DEFAULT (0),
    overdue_fee           DECIMAL(9,0)  NOT NULL CONSTRAINT DF_pay_overdue DEFAULT (0),
    discount              DECIMAL(9,0)  NOT NULL CONSTRAINT DF_pay_discount DEFAULT (0),
    billed_hours          SMALLINT      NULL,
    -- Virtual computed columns (0 bytes on disk)
    gross_amount          AS (base_fee + extra_hours_fee + peak_surcharge + overdue_fee),
    net_amount            AS (CASE WHEN transaction_type = 'REFUND'
                                   THEN -(base_fee + extra_hours_fee + peak_surcharge + overdue_fee - discount)
                                   ELSE  (base_fee + extra_hours_fee + peak_surcharge + overdue_fee - discount)
                              END),
    collected_amount      DECIMAL(9,0)  NULL,
    status                VARCHAR(20)   NOT NULL CONSTRAINT DF_pay_status DEFAULT ('PENDING'),
    payment_time          DATETIME2(0)  NOT NULL CONSTRAINT DF_pay_time DEFAULT (SYSDATETIME()),
    collected_by_staff_id SMALLINT      NULL,
    verified_by_staff_id  SMALLINT      NULL,
    verification_time     DATETIME2(0)  NULL,
    note                  NVARCHAR(500) NULL,
    CONSTRAINT PK_payment               PRIMARY KEY CLUSTERED (payment_id),
    CONSTRAINT FK_pay_booking           FOREIGN KEY (booking_id)            REFERENCES dbo.booking(booking_id),
    CONSTRAINT FK_pay_ticket            FOREIGN KEY (ticket_id)             REFERENCES dbo.ticket(ticket_id),
    CONSTRAINT FK_pay_pass_renewal      FOREIGN KEY (pass_renewal_id)       REFERENCES dbo.monthly_pass_renewal(renewal_id),
    CONSTRAINT FK_pay_overstay_debt     FOREIGN KEY (overstay_debt_id)      REFERENCES dbo.overstay_debt(overstay_debt_id),
    CONSTRAINT FK_pay_parent            FOREIGN KEY (parent_payment_id)     REFERENCES dbo.payment(payment_id),
    CONSTRAINT FK_pay_exception         FOREIGN KEY (exception_id)          REFERENCES dbo.operational_exception(exception_id),
    CONSTRAINT FK_pay_method            FOREIGN KEY (payment_method_id)     REFERENCES dbo.payment_method(payment_method_id),
    CONSTRAINT FK_pay_pricing_rule      FOREIGN KEY (pricing_rule_id)       REFERENCES dbo.pricing_rule(rule_id),
    CONSTRAINT FK_pay_collected_staff   FOREIGN KEY (collected_by_staff_id) REFERENCES dbo.staff(staff_id),
    CONSTRAINT FK_pay_verified_staff    FOREIGN KEY (verified_by_staff_id)  REFERENCES dbo.staff(staff_id),
    CONSTRAINT CK_pay_anchor_exclusive  CHECK (
        (CASE WHEN booking_id        IS NOT NULL THEN 1 ELSE 0 END) +
        (CASE WHEN ticket_id         IS NOT NULL THEN 1 ELSE 0 END) +
        (CASE WHEN pass_renewal_id   IS NOT NULL THEN 1 ELSE 0 END) +
        (CASE WHEN overstay_debt_id  IS NOT NULL THEN 1 ELSE 0 END) +
        (CASE WHEN parent_payment_id IS NOT NULL THEN 1 ELSE 0 END) = 1
    ),
    CONSTRAINT CK_pay_revenue_source    CHECK (revenue_source IN ('WALK_IN', 'STANDARD_BOOKING', 'MONTHLY_PASS', 'OVERDUE_FEE', 'REFUND', 'ADJUSTMENT')),
    CONSTRAINT CK_pay_txn_type          CHECK (transaction_type IN ('CHARGE', 'REFUND', 'FINE_ADJUSTMENT')),
    CONSTRAINT CK_pay_status            CHECK (status IN ('PENDING', 'PAID', 'COLLECTED', 'VERIFIED', 'FAILED', 'CANCELLED', 'REFUNDED')),
    CONSTRAINT CK_pay_amounts           CHECK (base_fee >= 0 AND extra_hours_fee >= 0 AND peak_surcharge >= 0 AND overdue_fee >= 0 AND discount >= 0
                                               AND (base_fee + extra_hours_fee + peak_surcharge + overdue_fee) >= discount)
);
CREATE UNIQUE NONCLUSTERED INDEX UQ_pay_vnpay_ref ON dbo.payment(vnpay_txn_ref) WHERE vnpay_txn_ref IS NOT NULL;
CREATE UNIQUE NONCLUSTERED INDEX UQ_pay_ticket_charge ON dbo.payment(ticket_id) WHERE ticket_id IS NOT NULL AND transaction_type = 'CHARGE';
CREATE INDEX IX_pay_time_source ON dbo.payment(payment_time, revenue_source, status);
GO

ALTER TABLE dbo.operational_exception
    ADD CONSTRAINT FK_oe_payment FOREIGN KEY (payment_id) REFERENCES dbo.payment(payment_id);
GO

CREATE TABLE dbo.payment_status_log (
    log_id          INT IDENTITY(1,1) NOT NULL,
    payment_id      INT           NOT NULL,
    staff_id        SMALLINT      NOT NULL,
    change_type     VARCHAR(12)   NOT NULL CONSTRAINT DF_psl_type DEFAULT ('TRANSITION'),
    previous_status VARCHAR(20)   NOT NULL,
    new_status      VARCHAR(20)   NOT NULL,
    amount_snapshot DECIMAL(9,0)  NULL,
    reason          NVARCHAR(500) NULL,
    created_at      DATETIME2(0)  NOT NULL CONSTRAINT DF_psl_created_at DEFAULT (SYSDATETIME()),
    CONSTRAINT PK_payment_status_log PRIMARY KEY CLUSTERED (log_id),
    CONSTRAINT FK_psl_payment        FOREIGN KEY (payment_id) REFERENCES dbo.payment(payment_id),
    CONSTRAINT FK_psl_staff          FOREIGN KEY (staff_id)   REFERENCES dbo.staff(staff_id),
    CONSTRAINT CK_psl_type           CHECK (change_type IN ('TRANSITION', 'OVERRIDE')),
    CONSTRAINT CK_psl_override_note  CHECK (change_type <> 'OVERRIDE' OR reason IS NOT NULL)
);
CREATE INDEX IX_psl_payment ON dbo.payment_status_log(payment_id, created_at);
GO

-- =====================================================================
-- DOMAIN 6: SUPPORT, BLACKLIST & SYSTEM GOVERNANCE (7 Tables; operational_exception above)
-- =====================================================================

CREATE TABLE dbo.support_case (
    case_id             INT IDENTITY(1,1) NOT NULL,
    case_category       VARCHAR(10)    NOT NULL, -- 'FEEDBACK' | 'ISSUE'
    customer_id         INT            NULL,
    guest_name          NVARCHAR(100)  NULL,
    guest_email         VARCHAR(100)   NULL,
    guest_plate         VARCHAR(20)    NULL,
    booking_id          INT            NULL,
    pass_id             INT            NULL,
    ticket_id           INT            NULL,
    case_type           VARCHAR(40)    NOT NULL,
    content             NVARCHAR(2000) NOT NULL,
    priority            VARCHAR(10)    NOT NULL CONSTRAINT DF_sc_priority DEFAULT ('MEDIUM'),
    status              VARCHAR(15)    NOT NULL CONSTRAINT DF_sc_status   DEFAULT ('OPEN'),
    staff_response      NVARCHAR(1000) NULL,
    staff_note          NVARCHAR(500)  NULL,
    staff_action        VARCHAR(15)    NULL,
    handled_by_staff_id SMALLINT       NULL,
    created_at          DATETIME2(0)   NOT NULL CONSTRAINT DF_sc_created_at DEFAULT (SYSDATETIME()),
    updated_at          DATETIME2(0)   NOT NULL CONSTRAINT DF_sc_updated_at DEFAULT (SYSDATETIME()),
    resolved_at         DATETIME2(0)   NULL,
    CONSTRAINT PK_support_case    PRIMARY KEY CLUSTERED (case_id),
    CONSTRAINT FK_sc_customer     FOREIGN KEY (customer_id)         REFERENCES dbo.customer(customer_id),
    CONSTRAINT FK_sc_booking      FOREIGN KEY (booking_id)          REFERENCES dbo.booking(booking_id),
    CONSTRAINT FK_sc_pass         FOREIGN KEY (pass_id)             REFERENCES dbo.monthly_pass(pass_id),
    CONSTRAINT FK_sc_ticket       FOREIGN KEY (ticket_id)           REFERENCES dbo.ticket(ticket_id),
    CONSTRAINT FK_sc_staff        FOREIGN KEY (handled_by_staff_id) REFERENCES dbo.staff(staff_id),
    CONSTRAINT CK_sc_category     CHECK (case_category IN ('FEEDBACK', 'ISSUE')),
    CONSTRAINT CK_sc_priority     CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    CONSTRAINT CK_sc_status       CHECK (status IN ('OPEN', 'IN_PROGRESS', 'RESOLVED', 'REJECTED', 'CLOSED', 'ESCALATED')),
    CONSTRAINT CK_sc_staff_action CHECK (staff_action IS NULL OR staff_action IN ('RELOCATE', 'CHECKOUT', 'REJECT')),
    CONSTRAINT CK_sc_identity     CHECK (customer_id IS NOT NULL OR guest_email IS NOT NULL OR guest_plate IS NOT NULL),
    CONSTRAINT CK_sc_issue_anchor CHECK (
        (case_category = 'FEEDBACK' AND booking_id IS NULL AND pass_id IS NULL AND ticket_id IS NULL) OR
        (case_category = 'ISSUE'    AND customer_id IS NOT NULL AND (
            (CASE WHEN booking_id IS NOT NULL THEN 1 ELSE 0 END) +
            (CASE WHEN pass_id    IS NOT NULL THEN 1 ELSE 0 END) +
            (CASE WHEN ticket_id  IS NOT NULL THEN 1 ELSE 0 END) = 1
        ))
    )
);
CREATE INDEX IX_sc_status_created ON dbo.support_case(case_category, status, created_at DESC);
CREATE INDEX IX_sc_customer       ON dbo.support_case(customer_id) WHERE customer_id IS NOT NULL;
GO

CREATE TABLE dbo.case_attachment (
    attachment_id   INT IDENTITY(1,1) NOT NULL,
    case_id         INT           NOT NULL,
    file_name       NVARCHAR(255) NOT NULL,
    file_path       VARCHAR(500)  NOT NULL,
    file_type       VARCHAR(50)   NOT NULL,
    file_size_bytes INT           NOT NULL,
    uploaded_at     DATETIME2(0)  NOT NULL CONSTRAINT DF_ca_uploaded_at DEFAULT (SYSDATETIME()),
    CONSTRAINT PK_case_attachment PRIMARY KEY CLUSTERED (attachment_id),
    CONSTRAINT FK_ca_support_case FOREIGN KEY (case_id) REFERENCES dbo.support_case(case_id) ON DELETE CASCADE,
    CONSTRAINT CK_ca_size         CHECK (file_size_bytes > 0)
);
CREATE INDEX IX_ca_case ON dbo.case_attachment(case_id);
GO

CREATE TABLE dbo.blacklist_entry (
    blacklist_id         INT IDENTITY(1,1) NOT NULL,
    entry_type           VARCHAR(15)    NOT NULL CONSTRAINT DF_bl_type DEFAULT ('MANUAL'),
    status               VARCHAR(16)    NOT NULL CONSTRAINT DF_bl_status DEFAULT ('ACTIVE'),
    -- Canonical references when subject is known in DB
    customer_id          INT            NULL,
    vehicle_id           INT            NULL,
    source_debt_id       INT            NULL,
    booking_id           INT            NULL,
    -- Unregistered external violator attributes (populated only when customer_id/vehicle_id is NULL)
    subject_name         NVARCHAR(100)  NULL,
    subject_email        VARCHAR(100)   NULL,
    subject_plate        VARCHAR(20)    NULL,
    reason               NVARCHAR(1000) NOT NULL,
    evidence_url         VARCHAR(500)   NULL,
    reported_by_staff_id SMALLINT       NULL,
    reviewed_by_staff_id SMALLINT       NULL,
    reviewed_at          DATETIME2(0)   NULL,
    review_note          NVARCHAR(500)  NULL,
    created_at           DATETIME2(0)   NOT NULL CONSTRAINT DF_bl_created_at DEFAULT (SYSDATETIME()),
    updated_at           DATETIME2(0)   NOT NULL CONSTRAINT DF_bl_updated_at DEFAULT (SYSDATETIME()),
    CONSTRAINT PK_blacklist_entry   PRIMARY KEY CLUSTERED (blacklist_id),
    CONSTRAINT FK_bl_customer       FOREIGN KEY (customer_id)          REFERENCES dbo.customer(customer_id),
    CONSTRAINT FK_bl_vehicle        FOREIGN KEY (vehicle_id)           REFERENCES dbo.vehicle(vehicle_id),
    CONSTRAINT FK_bl_source_debt    FOREIGN KEY (source_debt_id)       REFERENCES dbo.overstay_debt(overstay_debt_id),
    CONSTRAINT FK_bl_booking        FOREIGN KEY (booking_id)           REFERENCES dbo.booking(booking_id),
    CONSTRAINT FK_bl_reporter       FOREIGN KEY (reported_by_staff_id) REFERENCES dbo.staff(staff_id),
    CONSTRAINT FK_bl_reviewer       FOREIGN KEY (reviewed_by_staff_id) REFERENCES dbo.staff(staff_id),
    CONSTRAINT CK_bl_type           CHECK (entry_type IN ('MANUAL', 'REPORTED', 'FINANCIAL')),
    CONSTRAINT CK_bl_status         CHECK (status IN ('PENDING_REVIEW', 'ACTIVE', 'REJECTED', 'REVOKED')),
    CONSTRAINT CK_bl_identifier     CHECK (customer_id IS NOT NULL OR vehicle_id IS NOT NULL OR subject_email IS NOT NULL OR subject_plate IS NOT NULL),
    CONSTRAINT CK_bl_norm_email     CHECK (subject_email IS NULL OR subject_email = LOWER(LTRIM(RTRIM(subject_email)))),
    CONSTRAINT CK_bl_norm_plate     CHECK (subject_plate IS NULL OR subject_plate = UPPER(LTRIM(RTRIM(subject_plate)))),
    CONSTRAINT CK_bl_source_rule    CHECK ((entry_type = 'FINANCIAL' AND source_debt_id IS NOT NULL)
                                        OR (entry_type IN ('MANUAL', 'REPORTED') AND source_debt_id IS NULL AND reported_by_staff_id IS NOT NULL))
);
CREATE UNIQUE NONCLUSTERED INDEX UQ_bl_source_debt   ON dbo.blacklist_entry(source_debt_id) WHERE source_debt_id IS NOT NULL;
CREATE UNIQUE NONCLUSTERED INDEX UQ_bl_active_cust   ON dbo.blacklist_entry(customer_id)    WHERE customer_id IS NOT NULL AND status = 'ACTIVE';
CREATE UNIQUE NONCLUSTERED INDEX UQ_bl_active_veh    ON dbo.blacklist_entry(vehicle_id)     WHERE vehicle_id IS NOT NULL AND status = 'ACTIVE';
CREATE UNIQUE NONCLUSTERED INDEX UQ_bl_active_email  ON dbo.blacklist_entry(subject_email)  WHERE subject_email IS NOT NULL AND status = 'ACTIVE';
CREATE UNIQUE NONCLUSTERED INDEX UQ_bl_active_plate  ON dbo.blacklist_entry(subject_plate)  WHERE subject_plate IS NOT NULL AND status = 'ACTIVE';
GO

CREATE TABLE dbo.audit_log (
    audit_id    INT IDENTITY(1,1) NOT NULL,
    staff_id    SMALLINT       NULL,
    action      VARCHAR(80)    NOT NULL,
    target_type VARCHAR(50)    NULL,
    target_id   VARCHAR(50)    NULL,
    detail      NVARCHAR(1000) NULL,
    created_at  DATETIME2(0)   NOT NULL CONSTRAINT DF_audit_log_created_at DEFAULT (SYSDATETIME()),
    CONSTRAINT PK_audit_log       PRIMARY KEY CLUSTERED (audit_id),
    CONSTRAINT FK_audit_log_staff FOREIGN KEY (staff_id) REFERENCES dbo.staff(staff_id)
);
CREATE INDEX IX_audit_log_created ON dbo.audit_log(created_at DESC);
GO

CREATE TABLE dbo.system_config (
    config_key   VARCHAR(50)   NOT NULL,
    config_value NVARCHAR(100) NOT NULL,
    updated_at   DATETIME2(0)  NOT NULL CONSTRAINT DF_system_config_updated_at DEFAULT (SYSDATETIME()),
    CONSTRAINT PK_system_config PRIMARY KEY CLUSTERED (config_key)
);
GO

CREATE TABLE dbo.system_notification (
    notification_id INT IDENTITY(1,1) NOT NULL,
    event_type      VARCHAR(50)    NOT NULL,
    title           NVARCHAR(200)  NOT NULL,
    body            NVARCHAR(1000) NULL,
    target_role     VARCHAR(15)    NOT NULL CONSTRAINT DF_sn_role DEFAULT ('USER'),
    customer_id     INT            NULL,
    staff_id        SMALLINT       NULL,
    entity_type     VARCHAR(40)    NULL,
    entity_id       INT            NULL,
    is_read         BIT            NOT NULL CONSTRAINT DF_sn_read DEFAULT (0),
    created_at      DATETIME2(0)   NOT NULL CONSTRAINT DF_sn_created_at DEFAULT (SYSDATETIME()),
    CONSTRAINT PK_system_notification PRIMARY KEY CLUSTERED (notification_id),
    CONSTRAINT FK_sn_customer         FOREIGN KEY (customer_id) REFERENCES dbo.customer(customer_id) ON DELETE CASCADE,
    CONSTRAINT FK_sn_staff            FOREIGN KEY (staff_id)    REFERENCES dbo.staff(staff_id)    ON DELETE CASCADE,
    CONSTRAINT CK_sn_target           CHECK (
        (target_role = 'USER' AND ((customer_id IS NOT NULL AND staff_id IS NULL) OR (customer_id IS NULL AND staff_id IS NOT NULL))) OR
        (target_role IN ('ALL', 'STAFF', 'MANAGER', 'ADMIN') AND customer_id IS NULL AND staff_id IS NULL AND is_read = 0)
    )
);
CREATE INDEX IX_sn_customer ON dbo.system_notification(customer_id, created_at DESC) WHERE customer_id IS NOT NULL;
CREATE INDEX IX_sn_staff    ON dbo.system_notification(staff_id, created_at DESC)    WHERE staff_id IS NOT NULL;
CREATE INDEX IX_sn_role     ON dbo.system_notification(target_role, created_at DESC);
GO

-- =====================================================================
-- COMPATIBILITY & DERIVED VIEWS (Replaces Stored Aggregates & Cycles)
-- =====================================================================

CREATE VIEW dbo.vw_monthly_pass_summary AS
SELECT
    mp.pass_id,
    mp.pass_code,
    mp.customer_id,
    mp.vehicle_id,
    mp.plan_id,
    mp.start_date,
    mp.end_date,
    mp.status,
    COUNT(mpr.renewal_id)                           AS term_count,
    CASE WHEN COUNT(mpr.renewal_id) > 0
         THEN COUNT(mpr.renewal_id) - 1 ELSE 0 END  AS renewal_count,
    COALESCE(SUM(mpr.price_snapshot), 0)            AS total_paid,
    MAX(mpr.created_at)                             AS last_renewed_at
FROM dbo.monthly_pass mp
LEFT JOIN dbo.monthly_pass_renewal mpr ON mpr.pass_id = mp.pass_id
GROUP BY mp.pass_id, mp.pass_code, mp.customer_id, mp.vehicle_id, mp.plan_id, mp.start_date, mp.end_date, mp.status;
GO

CREATE VIEW dbo.vw_active_qr_card AS
SELECT
    c.card_id,
    c.card_code,
    c.qr_token,
    c.status          AS card_status,
    s.session_id      AS active_session_id,
    s.ticket_id       AS active_ticket_id,
    s.assigned_at
FROM dbo.qr_card c
LEFT JOIN dbo.qr_card_session s
       ON s.card_id = c.card_id AND s.status = 'ACTIVE';
GO

-- =====================================================================
-- STORED PROCEDURES
-- =====================================================================

CREATE OR ALTER PROCEDURE dbo.sp_disable_parking_slot
    @slot_id INT
AS
BEGIN
    SET NOCOUNT ON;
    IF EXISTS (SELECT 1 FROM dbo.parking_slot WHERE slot_id = @slot_id AND status = 'OCCUPIED')
    BEGIN
        RAISERROR ('Cannot disable an occupied slot', 16, 1);
        RETURN;
    END;
    UPDATE dbo.parking_slot SET status = 'DISABLED' WHERE slot_id = @slot_id;
END;
GO

USE [master];
GO
ALTER DATABASE [MainParkingDB] SET READ_WRITE;
GO
