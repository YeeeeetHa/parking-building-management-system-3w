/*
    Normalize Customer and Staff test accounts.

    Result:
      - Every existing Customer is named Customer 1, Customer 2, ...
      - The first five Customers use the five requested Gmail addresses.
      - Additional Customers use Gmail plus-addresses so Customer.email remains
        unique while messages still arrive in one of the five requested inboxes.
      - Staff contains exactly 20 accounts: five email groups x four roles.
      - Staff accounts are named Staff 1, Staff 2, ... Staff 20.

    Important:
      - Existing primary keys are retained so foreign-key relationships remain valid.
      - Existing passwords are retained. Newly inserted Staff rows copy the password
        hash from the first existing Staff account.
      - Sign in to Staff accounts by name (for example, Staff 1), because each email
        intentionally belongs to four different Staff accounts.
*/

USE [MainParkingDB];
GO

SET NOCOUNT ON;
SET XACT_ABORT ON;

BEGIN TRY
    BEGIN TRANSACTION;

    IF OBJECT_ID(N'dbo.Customer', N'U') IS NULL
        THROW 51000, 'dbo.Customer does not exist.', 1;

    IF OBJECT_ID(N'dbo.Staff', N'U') IS NULL
        THROW 51001, 'dbo.Staff does not exist.', 1;

    /* ================================================================
       1. Customer: sequential names and five controlled Gmail inboxes
       ================================================================ */
    IF OBJECT_ID('tempdb..#CustomerMap') IS NOT NULL DROP TABLE #CustomerMap;

    SELECT
        c.customer_id,
        ROW_NUMBER() OVER (ORDER BY c.customer_id) AS row_number
    INTO #CustomerMap
    FROM dbo.Customer AS c;

    /* Move emails to unique temporary values before swapping addresses. */
    UPDATE c
    SET c.email = CONCAT('__customer_', c.customer_id, '@migration.invalid')
    FROM dbo.Customer AS c
    INNER JOIN #CustomerMap AS m ON m.customer_id = c.customer_id;

    UPDATE c
    SET
        c.name = CONCAT(N'Customer ', m.row_number),
        c.email = CASE ((m.row_number - 1) % 5)
            WHEN 0 THEN CASE WHEN m.row_number <= 5
                THEN 'dphamtung123@gmail.com'
                ELSE CONCAT('dphamtung123+customer', m.row_number, '@gmail.com') END
            WHEN 1 THEN CASE WHEN m.row_number <= 5
                THEN 'phamankhangcm@gmail.com'
                ELSE CONCAT('phamankhangcm+customer', m.row_number, '@gmail.com') END
            WHEN 2 THEN CASE WHEN m.row_number <= 5
                THEN 'quocbaophulong@gmail.com'
                ELSE CONCAT('quocbaophulong+customer', m.row_number, '@gmail.com') END
            WHEN 3 THEN CASE WHEN m.row_number <= 5
                THEN 'baondq47@gmail.com'
                ELSE CONCAT('baondq47+customer', m.row_number, '@gmail.com') END
            ELSE CASE WHEN m.row_number <= 5
                THEN 'bruhfunnty@gmail.com'
                ELSE CONCAT('bruhfunnty+customer', m.row_number, '@gmail.com') END
        END
    FROM dbo.Customer AS c
    INNER JOIN #CustomerMap AS m ON m.customer_id = c.customer_id;

    /* ================================================================
       2. Staff: five emails, each with admin/manager/staff/attendant
       ================================================================ */
    DECLARE @RequiredStaffCount int = 20;
    DECLARE @CurrentStaffCount int = (SELECT COUNT(1) FROM dbo.Staff);
    DECLARE @StaffPassword varchar(255) =
        (SELECT TOP (1) [password] FROM dbo.Staff ORDER BY staff_id);

    IF @CurrentStaffCount > @RequiredStaffCount
        THROW 51002, 'More than 20 Staff rows exist. No changes were applied; review the data manually.', 1;

    IF @StaffPassword IS NULL OR LTRIM(RTRIM(@StaffPassword)) = ''
        THROW 51003, 'At least one existing Staff password is required as the template for new accounts.', 1;

    WHILE (SELECT COUNT(1) FROM dbo.Staff) < @RequiredStaffCount
    BEGIN
        DECLARE @InsertNumber int = (SELECT COUNT(1) + 1 FROM dbo.Staff);

        INSERT INTO dbo.Staff
            ([name], phone, email, [role], create_at, [status], [password],
             profile_picture, [description], failed_attempts, locked_until)
        VALUES
            (CONCAT(N'__STAFF_MIGRATION_', @InsertNumber, N'_', NEWID()),
             CONCAT('0988', RIGHT(CONCAT('000000', @InsertNumber), 6)),
             'dphamtung123@gmail.com',
             'staff', SYSDATETIME(), 'active', @StaffPassword,
             NULL, NULL, 0, NULL);
    END;

    IF OBJECT_ID('tempdb..#StaffMap') IS NOT NULL DROP TABLE #StaffMap;

    SELECT
        s.staff_id,
        ROW_NUMBER() OVER (ORDER BY s.staff_id) AS row_number
    INTO #StaffMap
    FROM dbo.Staff AS s;

    /* Avoid UQ_Staff_Name collisions when names are reassigned. */
    UPDATE s
    SET s.name = CONCAT(N'__STAFF_', s.staff_id, N'_', NEWID())
    FROM dbo.Staff AS s
    INNER JOIN #StaffMap AS m ON m.staff_id = s.staff_id;

    UPDATE s
    SET
        s.name = CONCAT(N'Staff ', m.row_number),
        s.email = CASE ((m.row_number - 1) / 4)
            WHEN 0 THEN 'dphamtung123@gmail.com'
            WHEN 1 THEN 'phamankhangcm@gmail.com'
            WHEN 2 THEN 'quocbaophulong@gmail.com'
            WHEN 3 THEN 'baondq47@gmail.com'
            ELSE 'bruhfunnty@gmail.com'
        END,
        s.role = CASE ((m.row_number - 1) % 4)
            WHEN 0 THEN 'admin'
            WHEN 1 THEN 'manager'
            WHEN 2 THEN 'staff'
            ELSE 'attendant'
        END,
        s.status = 'active',
        s.failed_attempts = 0,
        s.locked_until = NULL
    FROM dbo.Staff AS s
    INNER JOIN #StaffMap AS m ON m.staff_id = s.staff_id;

    /* Final safety assertions. */
    IF (SELECT COUNT(1) FROM dbo.Staff) <> @RequiredStaffCount
        THROW 51004, 'Staff account count validation failed.', 1;

    IF EXISTS (
        SELECT email
        FROM dbo.Staff
        GROUP BY email
        HAVING COUNT(1) <> 4 OR COUNT(DISTINCT LOWER(role)) <> 4
    )
        THROW 51005, 'Each Staff email must have exactly four distinct roles.', 1;

    IF (SELECT COUNT(DISTINCT email) FROM dbo.Staff) <> 5
        THROW 51006, 'Staff email group validation failed.', 1;

    COMMIT TRANSACTION;

    SELECT customer_id, name, email, status
    FROM dbo.Customer
    ORDER BY customer_id;

    SELECT staff_id, name, phone, email, role, status
    FROM dbo.Staff
    ORDER BY staff_id;
END TRY
BEGIN CATCH
    IF XACT_STATE() <> 0 ROLLBACK TRANSACTION;
    THROW;
END CATCH;
GO
