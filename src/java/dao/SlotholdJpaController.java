package dao;

import java.util.Date;
import java.util.List;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import lombok.Getter;
import utils.JpaFactory;

/**
 * JPA controller for temporary slot holds ({@code dbo.Slot_hold}).
 */
public class SlotholdJpaController extends BaseJpaDao<Object, Integer> {

    private static final String EXPIRE_SQL =
            "UPDATE dbo.Slot_hold SET status = 'expired', release_reason = 'hold expired' "
            + "WHERE LOWER(LTRIM(RTRIM(status))) = 'active' AND hold_until <= GETDATE()";

    public SlotholdJpaController(EntityManagerFactory emf) {
        super(emf);
    }

    public int expireSlotHolds() {
        return nativeUpdate(EXPIRE_SQL);
    }

    public SlotHoldResult acquireSlotHold(int slotId, Date arrivalTime, Date departureTime,
            String holdToken, int holdMinutes) {
        int bufferMinutes = 5;
        try {
            String bufStr = JpaFactory.get(SystemConfigJpaController.class).getValue("BOOKING_TURNAROUND_BUFFER_MINUTES");
            if (bufStr != null && !bufStr.trim().isEmpty()) {
                bufferMinutes = Math.max(0, Integer.parseInt(bufStr.trim()));
            }
        } catch (Exception ignored) {
        }
        final int buf = bufferMinutes;
        final int ttl = holdMinutes > 0 ? holdMinutes : 10;

        return inTx(em -> {
            nativeUpdate(em, EXPIRE_SQL);
            nativeUpdate(em,
                    "UPDATE dbo.Slot_hold SET status = 'released', release_reason = 'reselected slot', "
                    + "hold_until = CASE WHEN hold_until > GETDATE() THEN GETDATE() ELSE hold_until END "
                    + "WHERE hold_token = ? AND LOWER(LTRIM(RTRIM(status))) = 'active'",
                    holdToken);
            List<Object[]> rows = nativeRows(em,
                    "INSERT INTO dbo.Slot_hold (slot_id, hold_token, arrival_time, departure_time, hold_until, status) "
                    + "OUTPUT INSERTED.slot_hold_id, INSERTED.hold_until "
                    + "SELECT ?, ?, ?, ?, DATEADD(minute, ?, GETDATE()), 'active' "
                    + "WHERE NOT EXISTS (SELECT 1 FROM dbo.Booking b WITH (UPDLOCK, HOLDLOCK) WHERE b.slot_id = ? "
                    + "AND LOWER(LTRIM(RTRIM(b.status))) IN ('active','occupied','pending-approval','needs-review') "
                    + "AND b.target_time < DATEADD(minute, ?, ?) AND DATEADD(minute, -?, ?) < COALESCE(b.departure_time, DATEADD(hour, 2, b.target_time))) "
                    + "AND NOT EXISTS (SELECT 1 FROM dbo.Slot_hold h WHERE h.slot_id = ? "
                    + "AND LOWER(LTRIM(RTRIM(h.status))) = 'active' AND h.hold_until > GETDATE() "
                    + "AND h.arrival_time < DATEADD(minute, ?, ?) AND DATEADD(minute, -?, ?) < h.departure_time) "
                    + "AND EXISTS (SELECT 1 FROM dbo.Parking_slot ps "
                    + "JOIN dbo.Parking_area pa ON ps.area_id = pa.area_id "
                    + "LEFT JOIN dbo.Floor fl ON pa.floor_id = fl.floor_id "
                    + "LEFT JOIN dbo.Building bd ON fl.building_id = bd.building_id "
                    + "WHERE ps.slot_id = ? "
                    + "AND COALESCE(ps.is_active, 1) = 1 "
                    + "AND LOWER(LTRIM(RTRIM(COALESCE(ps.status, '')))) <> 'removed' "
                    + "AND COALESCE(pa.is_active, 1) = 1 "
                    + "AND UPPER(LTRIM(RTRIM(COALESCE(pa.status, 'ACTIVE')))) = 'ACTIVE' "
                    + "AND UPPER(LTRIM(RTRIM(COALESCE(fl.status, 'ACTIVE')))) = 'ACTIVE' "
                    + "AND UPPER(LTRIM(RTRIM(COALESCE(bd.status, 'ACTIVE')))) = 'ACTIVE') "
                    + "AND NOT EXISTS (SELECT 1 FROM dbo.Ticket t JOIN dbo.Booking b2 ON t.booking_id = b2.booking_id "
                    + "WHERE b2.slot_id = ? AND t.entry_time IS NOT NULL AND t.check_out_time IS NULL "
                    + "AND UPPER(LTRIM(RTRIM(COALESCE(t.status, '')))) NOT IN ('CANCELLED','EXPIRED'))",
                    slotId, holdToken, arrivalTime, departureTime, ttl,
                    slotId, buf, departureTime, buf, arrivalTime,
                    slotId, buf, departureTime, buf, arrivalTime,
                    slotId, slotId);
            if (rows.isEmpty()) {
                em.getTransaction().rollback();
                return SlotHoldResult.failure("That slot is no longer available for this time window.");
            }
            Object[] row = rows.get(0);
            return SlotHoldResult.success(toInt(row[0]), toNullableStr(row[1]));
        });
    }

    public boolean renewSlotHold(int holdId, String holdToken, int holdMinutes) {
        return nativeUpdate(
                "UPDATE dbo.Slot_hold SET hold_until = DATEADD(minute, ?, GETDATE()) "
                + "WHERE slot_hold_id = ? AND hold_token = ? AND LOWER(LTRIM(RTRIM(status))) = 'active' "
                + "AND hold_until > GETDATE()",
                holdMinutes > 0 ? holdMinutes : 10,
                holdId,
                holdToken != null ? holdToken.trim() : "") == 1;
    }

    public boolean releaseSlotHold(int holdId, String holdToken, String reason) {
        return nativeUpdate(
                "UPDATE dbo.Slot_hold SET status = 'released', release_reason = ?, "
                + "hold_until = CASE WHEN hold_until > GETDATE() THEN GETDATE() ELSE hold_until END "
                + "WHERE slot_hold_id = ? AND hold_token = ? AND LOWER(LTRIM(RTRIM(status))) = 'active'",
                reason != null ? reason : "released by client",
                holdId,
                holdToken != null ? holdToken.trim() : "") == 1;
    }

    /** Slot hold operation result. */
    @Getter
    public static final class SlotHoldResult {
        private final boolean success;
        private final int holdId;
        private final String holdUntil;
        private final String message;

        private SlotHoldResult(boolean success, int holdId, String holdUntil, String message) {
            this.success = success;
            this.holdId = holdId;
            this.holdUntil = holdUntil;
            this.message = message;
        }

        public static SlotHoldResult success(int holdId, String holdUntil) {
            return new SlotHoldResult(true, holdId, holdUntil, "Slot hold created.");
        }

        public static SlotHoldResult failure(String message) {
            return new SlotHoldResult(false, 0, null, message);
        }
    }
}
