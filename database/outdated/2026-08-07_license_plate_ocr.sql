USE [MainParkingDB];
GO

SET XACT_ABORT ON;
GO

/*
    License plate OCR history migration.

    OCR is advisory only: it records the image, provider result, confidence,
    and plate comparison result. QR check-in/check-out remains the primary
    authorization flow.
*/
BEGIN TRY
    BEGIN TRANSACTION;

    IF OBJECT_ID('dbo.License_plate_ocr_log', 'U') IS NULL
    BEGIN
        CREATE TABLE dbo.License_plate_ocr_log(
            ocr_id int IDENTITY(1,1) NOT NULL,
            ticket_id int NULL,
            booking_id int NULL,
            staff_id int NOT NULL,
            event_type varchar(20) NOT NULL CONSTRAINT DF_LicensePlateOcr_event_type DEFAULT ('UNKNOWN'),
            expected_plate varchar(30) NULL,
            detected_plate varchar(30) NULL,
            confidence decimal(8, 5) NULL,
            match_result varchar(30) NOT NULL,
            ocr_status varchar(30) NOT NULL,
            image_path nvarchar(500) NOT NULL,
            provider varchar(50) NOT NULL CONSTRAINT DF_LicensePlateOcr_provider DEFAULT ('PLATE_RECOGNIZER'),
            provider_response nvarchar(max) NULL,
            error_message nvarchar(500) NULL,
            created_at datetime2 NOT NULL CONSTRAINT DF_LicensePlateOcr_created_at DEFAULT (SYSDATETIME()),
            CONSTRAINT PK_License_plate_ocr_log PRIMARY KEY CLUSTERED (ocr_id ASC)
        );
    END

    IF OBJECT_ID('dbo.CK_LicensePlateOcr_event_type', 'C') IS NULL
        ALTER TABLE dbo.License_plate_ocr_log WITH CHECK
        ADD CONSTRAINT CK_LicensePlateOcr_event_type CHECK (event_type IN ('CHECK_IN', 'CHECK_OUT', 'UNKNOWN'));

    IF OBJECT_ID('dbo.CK_LicensePlateOcr_match_result', 'C') IS NULL
        ALTER TABLE dbo.License_plate_ocr_log WITH CHECK
        ADD CONSTRAINT CK_LicensePlateOcr_match_result CHECK (match_result IN ('MATCH', 'MISMATCH', 'UNREADABLE', 'OCR_UNAVAILABLE', 'NOT_COMPARED'));

    IF OBJECT_ID('dbo.CK_LicensePlateOcr_status', 'C') IS NULL
        ALTER TABLE dbo.License_plate_ocr_log WITH CHECK
        ADD CONSTRAINT CK_LicensePlateOcr_status CHECK (ocr_status IN ('SUCCESS', 'NO_PLATE', 'OCR_UNAVAILABLE', 'OCR_ERROR'));

    IF OBJECT_ID('dbo.FK_LicensePlateOcr_Ticket', 'F') IS NULL
        ALTER TABLE dbo.License_plate_ocr_log WITH CHECK
        ADD CONSTRAINT FK_LicensePlateOcr_Ticket FOREIGN KEY(ticket_id) REFERENCES dbo.Ticket(ticket_id);

    IF OBJECT_ID('dbo.FK_LicensePlateOcr_Booking', 'F') IS NULL
        ALTER TABLE dbo.License_plate_ocr_log WITH CHECK
        ADD CONSTRAINT FK_LicensePlateOcr_Booking FOREIGN KEY(booking_id) REFERENCES dbo.Booking(booking_id);

    IF OBJECT_ID('dbo.FK_LicensePlateOcr_Staff', 'F') IS NULL
        ALTER TABLE dbo.License_plate_ocr_log WITH CHECK
        ADD CONSTRAINT FK_LicensePlateOcr_Staff FOREIGN KEY(staff_id) REFERENCES dbo.Staff(staff_id);

    IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE object_id = OBJECT_ID('dbo.License_plate_ocr_log') AND name = 'IX_LicensePlateOcr_ticket_event')
        CREATE INDEX IX_LicensePlateOcr_ticket_event ON dbo.License_plate_ocr_log(ticket_id, event_type, created_at DESC);

    IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE object_id = OBJECT_ID('dbo.License_plate_ocr_log') AND name = 'IX_LicensePlateOcr_created_at')
        CREATE INDEX IX_LicensePlateOcr_created_at ON dbo.License_plate_ocr_log(created_at DESC);

    COMMIT TRANSACTION;
END TRY
BEGIN CATCH
    IF @@TRANCOUNT > 0 ROLLBACK TRANSACTION;
    THROW;
END CATCH;
GO
