/*
    Generalize the existing refund exception queue into an operational
    exception center while retaining all refund-specific data and workflows.
*/

IF OBJECT_ID('dbo.Refund_exception', 'U') IS NOT NULL
BEGIN
    IF EXISTS (
        SELECT 1 FROM sys.columns
        WHERE object_id = OBJECT_ID('dbo.Refund_exception')
          AND name = 'booking_id'
          AND is_nullable = 0
    )
        ALTER TABLE dbo.Refund_exception ALTER COLUMN booking_id int NULL;

    IF COL_LENGTH('dbo.Refund_exception', 'exception_category') IS NULL
        ALTER TABLE dbo.Refund_exception ADD exception_category varchar(50) NOT NULL
            CONSTRAINT DF_RefundException_category DEFAULT ('refund');

    IF COL_LENGTH('dbo.Refund_exception', 'title') IS NULL
        ALTER TABLE dbo.Refund_exception ADD title nvarchar(150) NULL;

    IF COL_LENGTH('dbo.Refund_exception', 'description') IS NULL
        ALTER TABLE dbo.Refund_exception ADD description nvarchar(1000) NULL;

    IF COL_LENGTH('dbo.Refund_exception', 'reference_type') IS NULL
        ALTER TABLE dbo.Refund_exception ADD reference_type varchar(50) NULL;

    IF COL_LENGTH('dbo.Refund_exception', 'reference_id') IS NULL
        ALTER TABLE dbo.Refund_exception ADD reference_id varchar(100) NULL;

    IF COL_LENGTH('dbo.Refund_exception', 'priority') IS NULL
        ALTER TABLE dbo.Refund_exception ADD priority varchar(20) NOT NULL
            CONSTRAINT DF_RefundException_priority DEFAULT ('medium');

    EXEC(N'UPDATE dbo.Refund_exception
             SET exception_category = ''refund''
           WHERE exception_category IS NULL OR LTRIM(RTRIM(exception_category)) = ''''');

    EXEC(N'UPDATE dbo.Refund_exception
             SET title = REPLACE(exception_type, ''_'', '' '')
           WHERE title IS NULL');

    EXEC(N'UPDATE dbo.Refund_exception
             SET description = refund_reason
           WHERE description IS NULL AND refund_reason IS NOT NULL');

    EXEC(N'UPDATE dbo.Refund_exception
             SET reference_type = ''booking'', reference_id = CAST(booking_id AS varchar(100))
           WHERE booking_id IS NOT NULL AND reference_type IS NULL');

    IF OBJECT_ID('dbo.CK_RefundException_priority', 'C') IS NULL
        EXEC(N'ALTER TABLE dbo.Refund_exception WITH CHECK ADD CONSTRAINT CK_RefundException_priority
            CHECK (priority IN (''low'', ''medium'', ''high'', ''critical''))');

    IF OBJECT_ID('dbo.CK_RefundException_status', 'C') IS NOT NULL
       AND OBJECT_DEFINITION(OBJECT_ID('dbo.CK_RefundException_status')) NOT LIKE '%acknowledged%'
        ALTER TABLE dbo.Refund_exception DROP CONSTRAINT CK_RefundException_status;

    IF OBJECT_ID('dbo.CK_RefundException_status', 'C') IS NULL
        EXEC(N'ALTER TABLE dbo.Refund_exception WITH CHECK ADD CONSTRAINT CK_RefundException_status CHECK (
            status IN (''pending_review'', ''acknowledged'', ''approved'', ''processing'', ''on_hold'',
                ''escalated'', ''failed'', ''manual_required'', ''resolved'', ''rejected'', ''cancelled'')
        )');

    IF NOT EXISTS (
        SELECT 1 FROM sys.indexes
        WHERE object_id = OBJECT_ID('dbo.Refund_exception')
          AND name = 'IX_RefundException_category_status_priority'
    )
        EXEC(N'CREATE INDEX IX_RefundException_category_status_priority
            ON dbo.Refund_exception (exception_category, status, priority, created_at DESC)
            INCLUDE (title, reference_type, reference_id, booking_id)');
END;
GO
