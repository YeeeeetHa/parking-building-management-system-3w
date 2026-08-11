package service;

import dto.Booking;
import dto.Ticket;
import utils.JpaFactory;
import utils.QRUtils;
import java.sql.Timestamp;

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
        public String action;
        public int ticketId;
        public int bookingId;
        public String slot;
        public String qrCardCode;
        public String customerName;
        public String customerPhone;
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
            Ticket ticket = em.find(Ticket.class, ticketId);
            if (ticket == null) {
                return null;
            }

            String storedToken = ticket.getQrToken();
            if (storedToken == null || storedToken.trim().isEmpty()) {
                storedToken = tokenFromQrText(ticket.getQrCode());
            }

            PreviewResult result = new PreviewResult();
            result.validToken = storedToken != null && storedToken.equals(token);
            result.ticketId = ticket.getTicketId();
            result.status = ticket.getStatus();
            result.qrCardCode = qrCardCode;
            result.entryTime = ts(ticket.getEntryTime());
            result.exitTime = ts(ticket.getCheckOutTime());

            Integer bookingId = ticket.getBookingId();
            if (bookingId == null || bookingId <= 0) {
                bookingId = resolveBookingIdFromNote(ticket.getNote());
            }

            if (bookingId != null) {
                Booking booking = em.find(Booking.class, bookingId);
                if (booking != null) {
                    result.bookingId = booking.getBookingId();
                    result.licensePlate = booking.getLicensePlate();
                    result.customerName = booking.getCustomerName();
                    result.customerPhone = booking.getCustomerPhone();
                    result.targetTime = ts(booking.getTargetTime());
                    result.slot = booking.getSlotId() != null
                            ? booking.getSlotId().getSlotCode() : null;
                    result.vehicleType = booking.getVehicleTypeId() != null
                            ? booking.getVehicleTypeId().getTypeName() : null;
                }
            }

            boolean hasEntry = ticket.getEntryTime() != null;
            boolean hasExit = ticket.getCheckOutTime() != null;
            result.action = !hasEntry && !hasExit && "active".equalsIgnoreCase(result.status)
                    ? "CHECK_IN" : "CHECK_OUT";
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

    private String ts(java.util.Date value) {
        if (value == null) return "";
        return value instanceof Timestamp ? value.toString()
                : new Timestamp(value.getTime()).toString();
    }
}
