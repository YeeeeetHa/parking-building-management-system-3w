/*
 * Damage incident workflow migration
 * Adds a dedicated manager-reviewed incident table and optional payment linkage.
 */

IF OBJECT_ID('dbo.Damage_incident', 'U') IS NULL
BEGIN
    CREATE TABLE dbo.Damage_incident (
        damage_incident_id INT IDENTITY(1,1) NOT NULL PRIMARY KEY,
        booking_id INT NOT NULL,
        ticket_id INT NULL,
        staff_id INT NOT NULL,
        customer_name NVARCHAR(100) NULL,
        customer_phone VARCHAR(15) NULL,
        license_plate VARCHAR(20) NULL,
        incident_description NVARCHAR(MAX) NOT NULL,
        estimated_cost DECIMAL(10,2) NOT NULL,
        damage_severity VARCHAR(20) NOT NULL,
        photo_urls NVARCHAR(MAX) NULL,
        status VARCHAR(30) NOT NULL CONSTRAINT DF_DamageIncident_status DEFAULT ('submitted'),
        reviewed_by INT NULL,
        review_note NVARCHAR(1000) NULL,
        final_charge_amount DECIMAL(10,2) NULL,
        charge_method VARCHAR(20) NULL,
        created_at DATETIME2 NOT NULL CONSTRAINT DF_DamageIncident_created_at DEFAULT (SYSDATETIME()),
        updated_at DATETIME2 NOT NULL CONSTRAINT DF_DamageIncident_updated_at DEFAULT (SYSDATETIME()),
        resolved_at DATETIME2 NULL
    );
END
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.foreign_keys WHERE name = 'FK_DamageIncident_Booking'
)
BEGIN
    ALTER TABLE dbo.Damage_incident
        ADD CONSTRAINT FK_DamageIncident_Booking
        FOREIGN KEY (booking_id) REFERENCES dbo.Booking(booking_id);
END
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.foreign_keys WHERE name = 'FK_DamageIncident_Ticket'
)
BEGIN
    ALTER TABLE dbo.Damage_incident
        ADD CONSTRAINT FK_DamageIncident_Ticket
        FOREIGN KEY (ticket_id) REFERENCES dbo.Ticket(ticket_id);
END
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.foreign_keys WHERE name = 'FK_DamageIncident_Staff'
)
BEGIN
    ALTER TABLE dbo.Damage_incident
        ADD CONSTRAINT FK_DamageIncident_Staff
        FOREIGN KEY (staff_id) REFERENCES dbo.Staff(staff_id);
END
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.foreign_keys WHERE name = 'FK_DamageIncident_ReviewedBy'
)
BEGIN
    ALTER TABLE dbo.Damage_incident
        ADD CONSTRAINT FK_DamageIncident_ReviewedBy
        FOREIGN KEY (reviewed_by) REFERENCES dbo.Staff(staff_id);
END
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes WHERE name = 'IX_DamageIncident_status_created_at' AND object_id = OBJECT_ID('dbo.Damage_incident')
)
BEGIN
    CREATE INDEX IX_DamageIncident_status_created_at
        ON dbo.Damage_incident(status, created_at DESC);
END
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.indexes WHERE name = 'IX_DamageIncident_booking_id' AND object_id = OBJECT_ID('dbo.Damage_incident')
)
BEGIN
    CREATE INDEX IX_DamageIncident_booking_id
        ON dbo.Damage_incident(booking_id);
END
GO

IF COL_LENGTH('dbo.Payment', 'damage_incident_id') IS NULL
BEGIN
    ALTER TABLE dbo.Payment ADD damage_incident_id INT NULL;
END
GO

IF NOT EXISTS (
    SELECT 1 FROM sys.foreign_keys WHERE name = 'FK_Payment_DamageIncident'
)
BEGIN
    ALTER TABLE dbo.Payment
        ADD CONSTRAINT FK_Payment_DamageIncident
        FOREIGN KEY (damage_incident_id) REFERENCES dbo.Damage_incident(damage_incident_id);
END
GO
