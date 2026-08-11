USE [MainParkingDB];
GO

SET XACT_ABORT ON;
GO

/*
    Fixed walk-in QR card migration.

    Each physical QR card can be assigned to exactly one active walk-in ticket.
    Checkout scans resolve the card back to that ticket, then release the card.
*/
BEGIN TRY
    BEGIN TRANSACTION;

    IF OBJECT_ID('dbo.QR_card', 'U') IS NULL
    BEGIN
        CREATE TABLE dbo.QR_card(
            card_id int IDENTITY(1,1) NOT NULL,
            card_code varchar(40) NOT NULL,
            qr_token varchar(255) NOT NULL,
            status varchar(20) NOT NULL CONSTRAINT DF_QR_card_status DEFAULT ('AVAILABLE'),
            active_ticket_id int NULL,
            created_at datetime2 NOT NULL CONSTRAINT DF_QR_card_created_at DEFAULT (SYSDATETIME()),
            updated_at datetime2 NOT NULL CONSTRAINT DF_QR_card_updated_at DEFAULT (SYSDATETIME()),
            CONSTRAINT PK_QR_card PRIMARY KEY CLUSTERED (card_id ASC),
            CONSTRAINT UQ_QR_card_code UNIQUE NONCLUSTERED (card_code ASC),
            CONSTRAINT UQ_QR_card_token UNIQUE NONCLUSTERED (qr_token ASC)
        );
    END

    IF OBJECT_ID('dbo.QR_card_session', 'U') IS NULL
    BEGIN
        CREATE TABLE dbo.QR_card_session(
            session_id int IDENTITY(1,1) NOT NULL,
            card_id int NOT NULL,
            ticket_id int NOT NULL,
            assigned_by_staff_id int NOT NULL,
            assigned_at datetime2 NOT NULL CONSTRAINT DF_QR_card_session_assigned_at DEFAULT (SYSDATETIME()),
            returned_by_staff_id int NULL,
            returned_at datetime2 NULL,
            status varchar(20) NOT NULL CONSTRAINT DF_QR_card_session_status DEFAULT ('ACTIVE'),
            CONSTRAINT PK_QR_card_session PRIMARY KEY CLUSTERED (session_id ASC)
        );
    END

    IF OBJECT_ID('dbo.CK_QR_card_status', 'C') IS NULL
        ALTER TABLE dbo.QR_card WITH CHECK
        ADD CONSTRAINT CK_QR_card_status CHECK (status IN ('AVAILABLE', 'IN_USE', 'LOST', 'DISABLED'));

    IF OBJECT_ID('dbo.CK_QR_card_session_status', 'C') IS NULL
        ALTER TABLE dbo.QR_card_session WITH CHECK
        ADD CONSTRAINT CK_QR_card_session_status CHECK (status IN ('ACTIVE', 'RETURNED', 'LOST'));

    IF OBJECT_ID('dbo.FK_QR_card_ActiveTicket', 'F') IS NULL
        ALTER TABLE dbo.QR_card WITH CHECK
        ADD CONSTRAINT FK_QR_card_ActiveTicket FOREIGN KEY(active_ticket_id) REFERENCES dbo.Ticket(ticket_id);

    IF OBJECT_ID('dbo.FK_QR_card_session_Card', 'F') IS NULL
        ALTER TABLE dbo.QR_card_session WITH CHECK
        ADD CONSTRAINT FK_QR_card_session_Card FOREIGN KEY(card_id) REFERENCES dbo.QR_card(card_id);

    IF OBJECT_ID('dbo.FK_QR_card_session_Ticket', 'F') IS NULL
        ALTER TABLE dbo.QR_card_session WITH CHECK
        ADD CONSTRAINT FK_QR_card_session_Ticket FOREIGN KEY(ticket_id) REFERENCES dbo.Ticket(ticket_id);

    IF OBJECT_ID('dbo.FK_QR_card_session_AssignedBy', 'F') IS NULL
        ALTER TABLE dbo.QR_card_session WITH CHECK
        ADD CONSTRAINT FK_QR_card_session_AssignedBy FOREIGN KEY(assigned_by_staff_id) REFERENCES dbo.Staff(staff_id);

    IF OBJECT_ID('dbo.FK_QR_card_session_ReturnedBy', 'F') IS NULL
        ALTER TABLE dbo.QR_card_session WITH CHECK
        ADD CONSTRAINT FK_QR_card_session_ReturnedBy FOREIGN KEY(returned_by_staff_id) REFERENCES dbo.Staff(staff_id);

    IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE object_id = OBJECT_ID('dbo.QR_card') AND name = 'UQ_QR_card_active_ticket')
        CREATE UNIQUE INDEX UQ_QR_card_active_ticket ON dbo.QR_card(active_ticket_id) WHERE active_ticket_id IS NOT NULL;

    IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE object_id = OBJECT_ID('dbo.QR_card_session') AND name = 'UQ_QR_card_session_active_card')
        CREATE UNIQUE INDEX UQ_QR_card_session_active_card ON dbo.QR_card_session(card_id) WHERE status = 'ACTIVE';

    IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE object_id = OBJECT_ID('dbo.QR_card') AND name = 'IX_QR_card_status')
        CREATE INDEX IX_QR_card_status ON dbo.QR_card(status);

    IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE object_id = OBJECT_ID('dbo.QR_card_session') AND name = 'IX_QR_card_session_ticket')
        CREATE INDEX IX_QR_card_session_ticket ON dbo.QR_card_session(ticket_id);

    IF NOT EXISTS (SELECT 1 FROM dbo.QR_card WHERE card_code = 'WALKIN-001')
        INSERT INTO dbo.QR_card(card_code, qr_token)
        VALUES ('WALKIN-001', 'walkin-card-001-fixed-token-2026');

    IF NOT EXISTS (SELECT 1 FROM dbo.QR_card WHERE card_code = 'WALKIN-002')
        INSERT INTO dbo.QR_card(card_code, qr_token)
        VALUES ('WALKIN-002', 'walkin-card-002-fixed-token-2026');

    IF NOT EXISTS (SELECT 1 FROM dbo.QR_card WHERE card_code = 'WALKIN-003')
        INSERT INTO dbo.QR_card(card_code, qr_token)
        VALUES ('WALKIN-003', 'walkin-card-003-fixed-token-2026');

    IF NOT EXISTS (SELECT 1 FROM dbo.QR_card WHERE card_code = 'WALKIN-004')
        INSERT INTO dbo.QR_card(card_code, qr_token)
        VALUES ('WALKIN-004', 'walkin-card-004-fixed-token-2026');

    IF NOT EXISTS (SELECT 1 FROM dbo.QR_card WHERE card_code = 'WALKIN-005')
        INSERT INTO dbo.QR_card(card_code, qr_token)
        VALUES ('WALKIN-005', 'walkin-card-005-fixed-token-2026');

    COMMIT TRANSACTION;
END TRY
BEGIN CATCH
    IF @@TRANCOUNT > 0 ROLLBACK TRANSACTION;
    THROW;
END CATCH;
GO
