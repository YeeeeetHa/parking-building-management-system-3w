/*
    Monthly analytics history seed
    --------------------------------
    Adds one completed booking session and one verified booking payment for
    every month from January 2025 through the current month.

    Safe to run more than once: Booking.idempotency_key is used as the stable
    marker, and missing Ticket/Payment children are repaired on later runs.
*/

SET NOCOUNT ON;
SET XACT_ABORT ON;

BEGIN TRY
    BEGIN TRANSACTION;

    DECLARE @slot_id int;
    DECLARE @vehicle_type_id int;
    DECLARE @payment_method_id int;
    DECLARE @staff_id int;

    SELECT TOP (1)
        @slot_id = s.slot_id,
        @vehicle_type_id = s.vehicle_type_id
    FROM dbo.Parking_slot AS s
    WHERE s.is_active = 1
      AND s.vehicle_type_id IS NOT NULL
    ORDER BY s.slot_id;

    SELECT TOP (1) @payment_method_id = pm.payment_method_id
    FROM dbo.Payment_method AS pm
    WHERE pm.is_active = 1
    ORDER BY CASE WHEN UPPER(pm.method_name) = 'CASH' THEN 0 ELSE 1 END,
             pm.payment_method_id;

    SELECT TOP (1) @staff_id = st.staff_id
    FROM dbo.Staff AS st
    WHERE UPPER(st.status) = 'ACTIVE'
    ORDER BY CASE WHEN LOWER(st.role) = 'admin' THEN 0 ELSE 1 END,
             st.staff_id;

    IF @slot_id IS NULL OR @vehicle_type_id IS NULL
        THROW 50001, 'Monthly analytics seed requires one active typed parking slot.', 1;

    IF @payment_method_id IS NULL
        THROW 50002, 'Monthly analytics seed requires one active payment method.', 1;

    DECLARE @month date = DATEFROMPARTS(2025, 1, 1);
    DECLARE @last_month date = DATEFROMPARTS(YEAR(GETDATE()), MONTH(GETDATE()), 1);

    WHILE @month <= @last_month
    BEGIN
        DECLARE @month_key char(6) = CONVERT(char(6), @month, 112);
        DECLARE @marker varchar(100) = 'ANALYTICS_MONTHLY_' + @month_key;
        DECLARE @plate varchar(20) = 'AN-' + @month_key;
        DECLARE @entry_time datetime = DATEADD(hour, 9, CAST(DATEADD(day, 14, @month) AS datetime));
        DECLARE @checkout_time datetime = DATEADD(hour, 2, @entry_time);
        DECLARE @amount decimal(10, 2) = 30000.00
            + (DATEDIFF(month, DATEFROMPARTS(2025, 1, 1), @month) * 2500.00);
        DECLARE @booking_id int;
        DECLARE @ticket_id int;

        -- SELECT assignment keeps the previous value when no row is found,
        -- so these IDs must be cleared explicitly for every month.
        SET @booking_id = NULL;
        SET @ticket_id = NULL;

        SELECT @booking_id = b.booking_id
        FROM dbo.Booking AS b
        WHERE b.idempotency_key = @marker;

        IF @booking_id IS NULL
        BEGIN
            INSERT INTO dbo.Booking
                (customer_name, customer_phone, customer_email, license_plate,
                 vehicle_type_id, slot_id, target_time, departure_time, created_at,
                 status, payment_method, source_type, created_by_staff_id,
                 idempotency_key)
            VALUES
                (N'Analytics Monthly Sample', '0900000000',
                 'analytics-seed@example.test', @plate,
                 @vehicle_type_id, @slot_id, @entry_time, @checkout_time, @month,
                 'completed', 'Cash', 'CUSTOMER', @staff_id, @marker);

            SET @booking_id = CONVERT(int, SCOPE_IDENTITY());
        END;

        SELECT @ticket_id = t.ticket_id
        FROM dbo.Ticket AS t
        WHERE t.booking_id = @booking_id;

        IF @ticket_id IS NULL
        BEGIN
            INSERT INTO dbo.Ticket
                (booking_id, check_in_by, entry_time, license_plate_snapshot,
                 qr_code, ticket_code, status, ticket_type,
                 expected_check_out_at, check_out_time, check_out_by, note)
            VALUES
                (@booking_id, @staff_id, @entry_time, @plate,
                 'analytics-history-' + @month_key, 'AH' + @month_key,
                 'checked-out', 'BOOKING', @checkout_time,
                 @checkout_time, @staff_id, N'Monthly analytics history seed');

            SET @ticket_id = CONVERT(int, SCOPE_IDENTITY());
        END;

        IF NOT EXISTS (
            SELECT 1
            FROM dbo.Payment AS p
            WHERE p.ticket_id = @ticket_id
              AND p.note = N'Monthly analytics history seed'
        )
        BEGIN
            INSERT INTO dbo.Payment
                (ticket_id, payment_method_id, amount, discount, final_amount,
                 payment_time, status, note, collected_by_staff_id,
                 verified_by_staff_id, verification_time, collected_amount,
                 revenue_source, base_fee)
            VALUES
                (@ticket_id, @payment_method_id, @amount, 0, @amount,
                 @checkout_time, 'Verified', N'Monthly analytics history seed',
                 @staff_id, @staff_id, @checkout_time, @amount,
                 'STANDARD_BOOKING', @amount);
        END;

        SET @month = DATEADD(month, 1, @month);
    END;

    COMMIT TRANSACTION;

    SELECT
        b.idempotency_key,
        b.target_time,
        t.ticket_id,
        p.payment_time,
        p.final_amount,
        p.status,
        p.revenue_source
    FROM dbo.Booking AS b
    JOIN dbo.Ticket AS t ON t.booking_id = b.booking_id
    JOIN dbo.Payment AS p ON p.ticket_id = t.ticket_id
    WHERE b.idempotency_key LIKE 'ANALYTICS_MONTHLY[_]%'
    ORDER BY b.target_time;
END TRY
BEGIN CATCH
    IF @@TRANCOUNT > 0 ROLLBACK TRANSACTION;
    THROW;
END CATCH;
