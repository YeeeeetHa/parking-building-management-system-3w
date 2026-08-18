/*
 * Repairs legacy/demo tickets that were created without booking_id.
 * Only unambiguous normalized-license-plate matches are backfilled.
 * The script is idempotent and can be run safely more than once.
 */
SET XACT_ABORT ON;

BEGIN TRY
    BEGIN TRANSACTION;

    UPDATE t
    SET t.license_plate_snapshot = v.license_plate
    FROM dbo.Ticket t
    JOIN dbo.Vehicle v ON v.vehicle_id = t.vehicle_id
    WHERE NULLIF(LTRIM(RTRIM(t.license_plate_snapshot)), '') IS NULL
      AND NULLIF(LTRIM(RTRIM(v.license_plate)), '') IS NOT NULL;

    /* First honor the legacy explicit BOOKING_ID=<id> note contract. */
    UPDATE t
    SET t.booking_id = b.booking_id
    FROM dbo.Ticket t
    JOIN dbo.Booking b
      ON t.note = 'BOOKING_ID=' + CAST(b.booking_id AS varchar(20))
    WHERE t.booking_id IS NULL
      AND NOT EXISTS (
          SELECT 1 FROM dbo.Ticket linked WHERE linked.booking_id = b.booking_id
      );

    /* Then match only plates that identify exactly one orphan ticket and one free booking. */
    ;WITH TicketPlate AS (
        SELECT t.ticket_id,
               UPPER(REPLACE(REPLACE(REPLACE(LTRIM(RTRIM(t.license_plate_snapshot)), '-', ''), ' ', ''), '.', '')) AS plate
        FROM dbo.Ticket t
        WHERE t.booking_id IS NULL
          AND NULLIF(LTRIM(RTRIM(t.license_plate_snapshot)), '') IS NOT NULL
    ),
    UniqueTicketPlate AS (
        SELECT plate, MIN(ticket_id) AS ticket_id
        FROM TicketPlate
        GROUP BY plate
        HAVING COUNT(*) = 1
    ),
    BookingPlate AS (
        SELECT b.booking_id,
               UPPER(REPLACE(REPLACE(REPLACE(LTRIM(RTRIM(b.license_plate)), '-', ''), ' ', ''), '.', '')) AS plate
        FROM dbo.Booking b
        WHERE NULLIF(LTRIM(RTRIM(b.license_plate)), '') IS NOT NULL
          AND NOT EXISTS (
              SELECT 1 FROM dbo.Ticket linked WHERE linked.booking_id = b.booking_id
          )
    ),
    UniqueBookingPlate AS (
        SELECT plate, MIN(booking_id) AS booking_id
        FROM BookingPlate
        GROUP BY plate
        HAVING COUNT(*) = 1
    )
    UPDATE t
    SET t.booking_id = b.booking_id
    FROM dbo.Ticket t
    JOIN UniqueTicketPlate tp ON tp.ticket_id = t.ticket_id
    JOIN UniqueBookingPlate b ON b.plate = tp.plate
    WHERE t.booking_id IS NULL;

    /* Ticket state is the authoritative session state for its linked booking. */
    UPDATE b
    SET b.status = CASE
        WHEN t.entry_time IS NOT NULL AND t.check_out_time IS NULL THEN 'occupied'
        WHEN t.check_out_time IS NOT NULL THEN 'completed'
        ELSE b.status
    END
    FROM dbo.Booking b
    JOIN dbo.Ticket t ON t.booking_id = b.booking_id
    WHERE t.entry_time IS NOT NULL;

    /* Every open, slot-backed session must occupy exactly its booking's slot. */
    UPDATE s
    SET s.status = 'Occupied'
    FROM dbo.Parking_slot s
    WHERE EXISTS (
        SELECT 1
        FROM dbo.Booking b
        JOIN dbo.Ticket t ON t.booking_id = b.booking_id
        WHERE b.slot_id = s.slot_id
          AND t.entry_time IS NOT NULL
          AND t.check_out_time IS NULL
    );

    /* Release stale Occupied flags that have no open session behind them. */
    UPDATE s
    SET s.status = CASE
        WHEN EXISTS (
            SELECT 1 FROM dbo.Booking b
            WHERE b.slot_id = s.slot_id
              AND LOWER(LTRIM(RTRIM(b.status))) IN
                  ('active', 'reserved', 'pending-approval', 'needs-review')
        ) THEN 'Reserved'
        ELSE 'Empty'
    END
    FROM dbo.Parking_slot s
    WHERE UPPER(LTRIM(RTRIM(s.status))) = 'OCCUPIED'
      AND NOT EXISTS (
          SELECT 1
          FROM dbo.Booking b
          JOIN dbo.Ticket t ON t.booking_id = b.booking_id
          WHERE b.slot_id = s.slot_id
            AND t.entry_time IS NOT NULL
            AND t.check_out_time IS NULL
      );

    COMMIT TRANSACTION;
END TRY
BEGIN CATCH
    IF @@TRANCOUNT > 0 ROLLBACK TRANSACTION;
    THROW;
END CATCH;
