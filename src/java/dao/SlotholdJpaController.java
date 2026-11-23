package dao;

import java.util.Date;
import java.util.List;
import javax.persistence.EntityManagerFactory;
import lombok.Getter;
import utils.JpaFactory;

/**
 * JPA controller for temporary slot holds ({@code slot_hold}).
 */
public class SlotholdJpaController extends BaseJpaDao<Object, Integer> {

    private static final String EXPIRE_SQL =
            "UPDATE slot_hold SET status = 'EXPIRED', release_reason = 'hold expired' "
            + "WHERE UPPER(BTRIM(status)) = 'ACTIVE' AND hold_until <= LOCALTIMESTAMP(0)";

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
                    "UPDATE slot_hold SET status = 'RELEASED', release_reason = 'reselected slot', "
                    + "hold_until = LEAST(hold_until, LOCALTIMESTAMP(0)) "
                    + "WHERE hold_token = ? AND UPPER(BTRIM(status)) = 'ACTIVE'",
                    holdToken);
            // Lock target slot row to serialize concurrent hold/booking acquisitions on the same slot
            nativeScalar(em, "SELECT slot_id FROM parking_slot WHERE slot_id = ? FOR UPDATE", slotId);
            List<Object[]> rows = nativeRows(em,
                    "INSERT INTO slot_hold (slot_id, hold_token, arrival_time, departure_time, hold_until, status) "
                    + "SELECT ?, ?, ?, ?, LOCALTIMESTAMP(0) + MAKE_INTERVAL(mins => ?), 'ACTIVE' "
                    + "WHERE NOT EXISTS (SELECT 1 FROM booking b WHERE b.slot_id = ? "
                    + "AND UPPER(BTRIM(b.status)) IN ('ACTIVE','CHECKED_IN','PENDING_APPROVAL','NEEDS_REVIEW','PENDING_PAYMENT') "
                    + "AND b.target_time < (? + MAKE_INTERVAL(mins => ?)) "
                    + "AND (? - MAKE_INTERVAL(mins => ?)) < COALESCE(b.departure_time, b.target_time + INTERVAL '2 hours')) "
                    + "AND NOT EXISTS (SELECT 1 FROM slot_hold h WHERE h.slot_id = ? "
                    + "AND UPPER(BTRIM(h.status)) = 'ACTIVE' AND h.hold_until > LOCALTIMESTAMP(0) "
                    + "AND h.arrival_time < (? + MAKE_INTERVAL(mins => ?)) "
                    + "AND (? - MAKE_INTERVAL(mins => ?)) < h.departure_time) "
                    + "AND EXISTS (SELECT 1 FROM parking_slot ps "
                    + "JOIN parking_area pa ON ps.area_id = pa.area_id "
                    + "JOIN floor fl ON pa.floor_id = fl.floor_id "
                    + "JOIN building bd ON fl.building_id = bd.building_id "
                    + "WHERE ps.slot_id = ? "
                    + "AND UPPER(BTRIM(ps.status)) NOT IN ('MAINTENANCE', 'DISABLED') "
                    + "AND UPPER(BTRIM(pa.status)) = 'ACTIVE' "
                    + "AND UPPER(BTRIM(fl.status)) = 'ACTIVE' "
                    + "AND UPPER(BTRIM(bd.status)) = 'ACTIVE') "
                    + "AND NOT EXISTS (SELECT 1 FROM ticket t JOIN booking b2 ON t.booking_id = b2.booking_id "
                    + "WHERE b2.slot_id = ? AND t.entry_time IS NOT NULL AND t.check_out_time IS NULL "
                    + "AND UPPER(BTRIM(COALESCE(t.status, ''))) NOT IN ('CANCELLED','LOST_CARD')) "
                    + "RETURNING slot_hold_id, hold_until",
                    slotId, holdToken, arrivalTime, departureTime, ttl,
                    slotId, departureTime, buf, arrivalTime, buf,
                    slotId, departureTime, buf, arrivalTime, buf,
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
                "UPDATE slot_hold SET hold_until = LOCALTIMESTAMP(0) + MAKE_INTERVAL(mins => ?) "
                + "WHERE slot_hold_id = ? AND hold_token = ? AND UPPER(BTRIM(status)) = 'ACTIVE' "
                + "AND hold_until > LOCALTIMESTAMP(0)",
                holdMinutes > 0 ? holdMinutes : 10,
                holdId,
                holdToken != null ? holdToken.trim() : "") == 1;
    }

    public boolean releaseSlotHold(int holdId, String holdToken, String reason) {
        return nativeUpdate(
                "UPDATE slot_hold SET status = 'RELEASED', release_reason = ?, "
                + "hold_until = LEAST(hold_until, LOCALTIMESTAMP(0)) "
                + "WHERE slot_hold_id = ? AND hold_token = ? AND UPPER(BTRIM(status)) = 'ACTIVE'",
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
