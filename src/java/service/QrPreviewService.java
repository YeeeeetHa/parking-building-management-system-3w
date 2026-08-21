package service;

import dto.Booking;
import dto.Ticket;
import utils.JpaFactory;
import utils.QRUtils;
import java.sql.Timestamp;
import java.util.List;

import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;

/**
 * QrPreviewService — loads ticket preview data for the QR scan preview screen.
 *
 * <p>Uses existing JPA entities (Ticket, Booking) for multi-table joins.
 * Migrated from raw JDBC (DbUtils).</p>
 */
public class QrPreviewService {

    private static final String BOOKING_NOTE_PREFIX = "BOOKING:";

    /* ── Result type ───────────────────────────────────────────────────────── */

    public static class PreviewResult {
        public boolean validToken;
        public boolean earlyArrival;
        public String action;
        public int ticketId;
        public int bookingId;
        public String slot;
        public String slotStatus;
        public boolean relocationRequired;
        public String qrCardCode;
        public String customerName;
        public String licensePlate;
        public String vehicleType;
        public String targetTime;
        public String entryTime;
        public String exitTime;
        public String status;
    }

    /* ── Database operations ───────────────────────────────────────────────── */

    public PreviewResult loadPreview(int ticketId, String token, String qrCardCode) {
        EntityManagerFactory emf = JpaFactory.getEntityManagerFactory();
        EntityManager em = emf.createEntityManager();
        try {
            List<?> rows = em.createNativeQuery(
                "SELECT status, entry_time, check_out_time, booking_id, note, qr_token, qr_code FROM dbo.Ticket WHERE ticket_id = ?")
                .setParameter(1, ticketId)
                .getResultList();
            if (rows.isEmpty()) {
                return null;
            }
            Object[] columns = (Object[]) rows.get(0);
            String ticketStatus = columns[0] != null ? columns[0].toString().trim() : "";
            java.util.Date entryTime = (java.util.Date) columns[1];
            java.util.Date checkOutTime = (java.util.Date) columns[2];
            Integer bookingId = columns[3] != null ? ((Number) columns[3]).intValue() : null;
            String note = columns[4] != null ? columns[4].toString().trim() : "";
            String qrToken = columns[5] != null ? columns[5].toString().trim() : "";
            String qrCode = columns[6] != null ? columns[6].toString().trim() : "";

            String storedToken = qrToken;
            if (storedToken.isEmpty() && !qrCode.isEmpty()) {
                storedToken = tokenFromQrText(qrCode);
            }

            PreviewResult result = new PreviewResult();
            result.validToken = storedToken != null && storedToken.equals(token);
            result.ticketId = ticketId;
            result.status = ticketStatus;
            result.qrCardCode = qrCardCode;
            result.entryTime = ts(entryTime);
            result.exitTime = ts(checkOutTime);

            if (bookingId == null || bookingId <= 0) {
                bookingId = resolveBookingIdFromNote(note);
            }

            Booking booking = null;
            if (bookingId != null) {
                booking = em.find(Booking.class, bookingId);
                if (booking != null) {
                    result.bookingId = booking.getBookingId();
                    result.licensePlate = booking.getLicensePlate();
                    result.customerName = booking.getCustomerName();
                    result.targetTime = ts(booking.getTargetTime());
                    result.slot = booking.getSlotId() != null
                            ? booking.getSlotId().getSlotCode() : null;
                    result.slotStatus = booking.getSlotId() != null
                            ? booking.getSlotId().getStatus() : null;
                    result.vehicleType = booking.getVehicleTypeId() != null
                            ? booking.getVehicleTypeId().getTypeName() : null;
                }
            }

            boolean hasEntry = entryTime != null;
            boolean hasExit = checkOutTime != null;
            result.action = !hasEntry && !hasExit && "active".equalsIgnoreCase(result.status)
                    ? "CHECK_IN" : "CHECK_OUT";
            result.relocationRequired = "CHECK_IN".equals(result.action)
                    && booking != null
                    && "active".equalsIgnoreCase(booking.getStatus())
                    && ("occupied".equalsIgnoreCase(result.slotStatus)
                    || "maintenance".equalsIgnoreCase(result.slotStatus));

            // A stale/rotated token should not mask the more useful "too early"
            // message when the customer is simply ahead of the check-in window.
            if ("CHECK_IN".equals(result.action) && !result.validToken
                    && booking != null && booking.getTargetTime() != null) {
                int earlyCheckInMinutes = 30;
                try {
                    String configured = JpaFactory.getSystemConfigController()
                            .getValue("EARLY_CHECK_IN_MINUTES");
                    if (configured != null && !configured.trim().isEmpty()) {
                        earlyCheckInMinutes = Integer.parseInt(configured.trim());
                    }
                } catch (Exception ignored) {
                    // keep default
                }
                java.time.LocalDateTime now = java.time.LocalDateTime.now();
                java.time.LocalDateTime target = new java.sql.Timestamp(
                        booking.getTargetTime().getTime()).toLocalDateTime();
                result.earlyArrival = now.isBefore(
                        target.minusMinutes(Math.max(0, earlyCheckInMinutes)));
            }
            return result;
        } finally {
            em.close();
        }
    }

    /* ── Helpers ───────────────────────────────────────────────────────────── */

    private Integer resolveBookingIdFromNote(String note) {
        if (note == null || !note.startsWith(BOOKING_NOTE_PREFIX)) return null;
        try {
            return Integer.parseInt(note.substring(BOOKING_NOTE_PREFIX.length()).trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String tokenFromQrText(String qrText) {
        QRUtils.ParsedQRCode parsed = QRUtils.parse(qrText);
        return parsed != null ? parsed.getToken() : null;
    }

    private String readStoredToken(EntityManager em, int ticketId) {
        List<?> rows = em.createNativeQuery(
                "SELECT qr_token, qr_code FROM dbo.Ticket WHERE ticket_id = ?")
                .setParameter(1, ticketId)
                .getResultList();
        if (rows.isEmpty()) {
            return null;
        }
        Object[] columns = (Object[]) rows.get(0);
        String stored = columns[0] != null ? columns[0].toString().trim() : "";
        if (!stored.isEmpty()) {
            return stored;
        }
        return columns.length > 1 && columns[1] != null
                ? tokenFromQrText(columns[1].toString()) : null;
    }

    private String ts(java.util.Date value) {
        if (value == null) return "";
        return value instanceof Timestamp ? value.toString()
                : new Timestamp(value.getTime()).toString();
    }
}
