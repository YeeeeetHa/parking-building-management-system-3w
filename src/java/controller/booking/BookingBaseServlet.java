package controller.booking;

import java.io.IOException;
import java.security.SecureRandom;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.math.BigDecimal;
import utils.GmailNotifier;
import utils.OtpStore;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.persistence.EntityManager;

import dao.AuditlogJpaController;
import dao.BookingJpaController;
import dao.BookingJpaController.BookingOperationResult;
import dao.BookingJpaController.CustomerCancellationSummary;
import dao.CustomerJpaController;
import dao.MonthlyPassJpaController;
import dao.TicketJpaController;
import dao.VehicleJpaController;
import utils.CustomerSessionManager;
import utils.SessionManager;
import dto.Booking;
import dto.Customer;
import dto.MonthlyPass;
import dto.Parkingslot;
import dto.Ticket;
import dto.Vehicle;
import dto.Vehicletype;

import utils.AuthUtils;
import utils.InputValidator;
import utils.JpaFactory;

/**
 * Shared base for the booking servlets (split from the former
 * {@code BookingAPIController}). Holds the DAO references, authorization
 * helpers, JSON utilities, and booking serialization helpers used across the
 * {@code controller.booking} package.
 */
public abstract class BookingBaseServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    protected static final String DATE_PATTERN = "yyyy-MM-dd'T'HH:mm:ss";
    protected static final int TRACK_OTP_EXPIRY_SECONDS = 300;
    protected static final SecureRandom OTP_RANDOM = new SecureRandom();

    protected final BookingJpaController bookingDao = JpaFactory.getBookingController();
    protected final CustomerJpaController customerDao = JpaFactory.getCustomerController();
    protected final MonthlyPassJpaController monthlyPassDao = JpaFactory.getMonthlyPassController();
    protected final VehicleJpaController vehicleDao = JpaFactory.getVehicleController();
    protected final TicketJpaController ticketDao = JpaFactory.getTicketController();
    protected final AuditlogJpaController auditLogDao = JpaFactory.getAuditlogController();
    protected final CustomerSessionManager customerSessionDao = CustomerSessionManager.getInstance();

    /* SessionManager uses the JPA-backed StaffJpaController for role lookups
       while maintaining the same in-memory token registry. */
    protected final SessionManager sessionDao = new SessionManager(JpaFactory.getStaffController());

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");
        response.setStatus(HttpServletResponse.SC_OK);
    }

    /* ── Authorization helpers ─────────────────────── */

    protected String requireOps(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return AuthUtils.requireRole(request, response, sessionDao, "manager", "staff", "attendant");
    }

    /**
     * Authorizes staff who may check vehicles in, out, or relocate them.
     * Attendants are included as the on-the-ground operators.
     */
    protected String requireManualOps(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return AuthUtils.requireRole(request, response, sessionDao, "manager", "staff", "attendant");
    }

    protected String requireManager(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return AuthUtils.requireRole(request, response, sessionDao, "manager");
    }

    protected String requireAdmin(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return AuthUtils.requireRole(request, response, sessionDao, "manager");
    }

    /* ── Ticket lookup ─────────────────────────────── */

    /**
     * Returns the latest ticket for a booking, used to enrich relocation
     * suggestions with the real session window.
     */
    protected Ticket findLatestTicket(Integer bookingId) {
        if (bookingId == null) return null;
        EntityManager em = ticketDao.getEntityManager();
        try {
            List<Ticket> results = em.createQuery(
                    "SELECT t FROM Ticket t WHERE t.bookingId = :bookingId ORDER BY t.ticketId DESC",
                    Ticket.class)
                    .setParameter("bookingId", bookingId)
                    .setMaxResults(1)
                    .getResultList();
            return results.isEmpty() ? null : results.get(0);
        } finally {
            em.close();
        }
    }

    /* ── JSON helpers ──────────────────────────────── */

    protected void appendFullBookingJson(StringBuilder json, Booking booking) {
        json.append('{');
        appendJsonNumber(json, "bookingId", booking.getBookingId()).append(',');
        appendJsonString(json, "customerName", booking.getCustomerName()).append(',');
        appendJsonString(json, "customerPhone", booking.getCustomerPhone()).append(',');
        appendJsonString(json, "customerEmail", booking.getCustomerEmail()).append(',');
        appendJsonString(json, "licensePlate", booking.getLicensePlate()).append(',');
        appendJsonNumber(json, "vehicleTypeId", booking.getVehicleTypeId() == null ? null : booking.getVehicleTypeId().getVehicleTypeId()).append(',');
        appendJsonString(json, "vehicleTypeName", vehicleTypeName(booking)).append(',');
        appendJsonNumber(json, "slotId", booking.getSlotId() == null ? null : booking.getSlotId().getSlotId()).append(',');
        appendJsonString(json, "slotCode", slotCode(booking.getSlotId())).append(',');
        appendJsonString(json, "areaCode", areaCode(booking.getSlotId())).append(',');
        appendJsonString(json, "targetTime", formatDate(booking.getTargetTime())).append(',');
        appendJsonString(json, "departureTime", formatDate(booking.getDepartureTime())).append(',');
        appendJsonNumber(json, "overstayMinutes", booking.getOverstayMinutes()).append(',');
        appendJsonNumber(json, "overstayPenalty", booking.getOverstayPenalty()).append(',');
        appendJsonString(json, "createdAt", formatDate(booking.getCreatedAt())).append(',');
        appendJsonString(json, "status", booking.getStatus()).append(',');
        appendJsonString(json, "paymentMethod", booking.getPaymentMethod()).append(',');
        appendJsonString(json, "cancellationReason", booking.getCancellationReason()).append(',');
        appendJsonString(json, "editReason", booking.getEditReason()).append(',');
        appendJsonString(json, "bookingType", resolveBookingType(booking)).append(',');
        appendJsonString(json, "sourceType", booking.getSourceType() != null ? booking.getSourceType() : "ONLINE");
        json.append('}');
    }

    protected void appendTrackingBookingJson(StringBuilder json, Booking booking) {
        CustomerCancellationSummary refund = bookingDao.findCustomerCancellationSummary(booking.getBookingId());
        json.append('{');
        appendJsonNumber(json, "bookingId", booking.getBookingId()).append(',');
        appendJsonString(json, "customerName", booking.getCustomerName()).append(',');
        appendJsonString(json, "customerPhone", booking.getCustomerPhone()).append(',');
        appendJsonString(json, "customerEmail", booking.getCustomerEmail()).append(',');
        appendJsonString(json, "licensePlate", booking.getLicensePlate()).append(',');
        appendJsonString(json, "vehicleTypeName", vehicleTypeName(booking)).append(',');
        appendJsonString(json, "slotCode", slotCode(booking.getSlotId())).append(',');
        appendJsonString(json, "areaCode", areaCode(booking.getSlotId())).append(',');
        appendJsonString(json, "targetTime", formatDate(booking.getTargetTime())).append(',');
        appendJsonString(json, "departureTime", formatDate(booking.getDepartureTime())).append(',');
        appendJsonNumber(json, "overstayPenalty", booking.getOverstayPenalty()).append(',');
        appendJsonString(json, "createdAt", formatDate(booking.getCreatedAt())).append(',');
        appendJsonString(json, "status", booking.getStatus()).append(',');
        appendJsonString(json, "paymentMethod", booking.getPaymentMethod()).append(',');
        appendJsonString(json, "cancellationReason", booking.getCancellationReason()).append(',');
        appendJsonNumber(json, "originalAmount", refund == null ? null : refund.getOriginalAmount()).append(',');
        appendJsonNumber(json, "refundAmount", refund == null ? null : refund.getRefundAmount()).append(',');
        appendJsonNumber(json, "retainedAmount", refund == null ? null : refund.getRetainedAmount()).append(',');
        appendJsonNumber(json, "refundPercentage", refund == null ? null : refund.getRefundPercentage()).append(',');
        appendJsonString(json, "refundStatus", refund == null ? "" : refund.getRefundStatus()).append(',');
        appendJsonString(json, "bookingType", resolveBookingType(booking)).append(',');
        appendJsonString(json, "sourceType", booking.getSourceType() != null ? booking.getSourceType() : "ONLINE");
        json.append('}');
    }

    protected void appendAttendantBookingJson(StringBuilder json, Booking booking) {
        json.append('{');
        appendJsonNumber(json, "bookingId", booking.getBookingId()).append(',');
        appendJsonString(json, "vehiclePlate", booking.getLicensePlate()).append(',');
        appendJsonString(json, "bookingStatus", booking.getStatus()).append(',');
        appendJsonString(json, "checkInState", checkInState(booking.getStatus())).append(',');
        appendJsonString(json, "checkOutState", checkOutState(booking.getStatus())).append(',');
        appendJsonString(json, "bookingType", resolveBookingType(booking));
        json.append('}');
    }

    protected String resolveBookingType(Booking booking) {
        String source = booking.getSourceType();
        if (source != null && !source.trim().isEmpty()) {
            String clean = source.trim().toUpperCase();
            if (clean.equals("MONTHLY_PASS") || clean.equals("ACCOUNT_LINKED") || clean.equals("WALK_IN") || clean.equals("GUEST")) {
                return clean;
            }
            if (clean.equals("STAFF") || clean.equals("WALKIN")) return "WALK_IN";
        }
        if (booking.getCustomer() != null) return "ACCOUNT_LINKED";
        if (booking.getCreatedByStaff() != null) return "WALK_IN";
        return "GUEST";
    }

    protected StringBuilder appendJsonString(StringBuilder json, String name, String value) {
        return json.append('"').append(name).append("\":\"").append(escapeJson(value)).append('"');
    }

    protected StringBuilder appendJsonNumber(StringBuilder json, String name, Number value) {
        return json.append('"').append(name).append("\":").append(value == null ? "null" : value);
    }

    protected void writeTrackingBookings(HttpServletResponse response, List<Booking> bookings,
            String verification) throws IOException {
        StringBuilder json = new StringBuilder("{\"success\":true,\"verification\":\"")
                .append(escapeJson(verification)).append("\",\"bookings\":[");
        for (int index = 0; index < bookings.size(); index++) {
            appendTrackingBookingJson(json, bookings.get(index));
            if (index + 1 < bookings.size()) {
                json.append(',');
            }
        }
        json.append("]}");
        response.getWriter().write(json.toString());
    }

    /* ── Response helpers ─────────────────────────── */

    protected void prepareJson(HttpServletResponse response) {
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Access-Control-Allow-Origin", "*");
    }

    protected void writeError(HttpServletResponse response, int status, String message) throws IOException {
        prepareJson(response);
        response.setStatus(status);
        response.getWriter().write("{\"success\":false,\"message\":\"" + escapeJson(message) + "\"}");
    }

    protected void writeOperationError(HttpServletResponse response, BookingOperationResult result) throws IOException {
        int status = "SLOT_UNAVAILABLE".equals(result.getCode()) || "SLOT_CONFLICT".equals(result.getCode())
                ? HttpServletResponse.SC_CONFLICT : HttpServletResponse.SC_BAD_REQUEST;
        writeError(response, status, result.getMessage());
    }

    protected void handleServerError(HttpServletResponse response, String message, Exception exception) throws IOException {
        log(message, exception);
        writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, message);
    }

    protected void recordAudit(String token, String action, Integer bookingId, String detail) {
        try {
            String staffId = sessionDao.getStaffIdByToken(token);
            auditLogDao.record(staffId == null ? null : Integer.valueOf(staffId), action, "Booking",
                    String.valueOf(bookingId), detail);
        } catch (Exception exception) {
            log("Booking operation succeeded but audit logging failed", exception);
        }
    }

    /* ── Parsing and formatting helpers ───────────── */

    protected Integer parsePositiveId(String value) {
        try {
            int parsed = Integer.parseInt(trim(value));
            return parsed > 0 ? Integer.valueOf(parsed) : null;
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    protected Date parseDate(String value) {
        try {
            return new SimpleDateFormat(DATE_PATTERN).parse(trim(value));
        } catch (Exception exception) {
            return null;
        }
    }

    protected String formatDate(Date value) {
        return value == null ? "" : new SimpleDateFormat(DATE_PATTERN).format(value);
    }

    protected String trim(String value) {
        return value == null ? "" : value.trim();
    }

    protected Booking firstBookingWithEmail(List<Booking> bookings) {
        if (bookings == null) return null;
        for (Booking booking : bookings) {
            if (booking != null && isValidEmail(normalizeEmail(booking.getCustomerEmail()))) {
                return booking;
            }
        }
        return null;
    }

    protected String trackOtpKey(String email) {
        return "booking-track:" + normalizeEmail(email);
    }

    protected String generateOtp() {
        return String.valueOf(100000 + OTP_RANDOM.nextInt(900000));
    }

    protected String normalizeEmail(String email) {
        return trim(email).toLowerCase(Locale.ROOT);
    }

    protected String normalizePhone(String phone) {
        return trim(phone).replaceAll("[^0-9]", "");
    }

    protected String normalizePlate(String plate) {
        return trim(plate).replaceAll("[^A-Za-z0-9]", "").toUpperCase(Locale.ROOT);
    }

    protected boolean isAccountContact(String query, Customer customer) {
        boolean emailMatch = !normalizeEmail(query).isEmpty()
                && normalizeEmail(query).equals(normalizeEmail(customer.getEmail()));
        String queryPhone = normalizePhone(query);
        boolean phoneMatch = !queryPhone.isEmpty() && queryPhone.equals(normalizePhone(customer.getPhone()));
        return emailMatch || phoneMatch;
    }

    protected boolean hasBookingPlate(List<Booking> bookings, String plate) {
        for (Booking booking : bookings) {
            if (plate.equals(normalizePlate(booking.getLicensePlate()))) {
                return true;
            }
        }
        return false;
    }

    protected boolean hasRegisteredPlate(Integer customerId, String plate) {
        for (Vehicle vehicle : vehicleDao.findByCustomerId(customerId)) {
            if (plate.equals(normalizePlate(vehicle.getLicensePlate()))) {
                return true;
            }
        }
        return false;
    }

    protected boolean hasMonthlyPassPlate(Integer customerId, String plate) {
        for (MonthlyPass monthlyPass : monthlyPassDao.findByCustomerId(customerId)) {
            if (plate.equals(normalizePlate(monthlyPass.getLicensePlate()))) {
                return true;
            }
        }
        return false;
    }

    protected Integer resolveCustomerId(HttpServletRequest request) {
        String authorization = request.getHeader("Authorization");
        if (authorization != null && authorization.startsWith("Bearer ")) {
            String token = authorization.substring(7).trim();
            Integer customerId = customerSessionDao.getCustomerIdByToken(token);
            if (customerId != null) {
                customerSessionDao.touchToken(token);
                return customerId;
            }
        }

        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if ("SP_CUST_AUTH".equals(cookie.getName())) {
                    Integer customerId = customerSessionDao.getCustomerIdByToken(cookie.getValue());
                    if (customerId != null) {
                        customerSessionDao.touchToken(cookie.getValue());
                        return customerId;
                    }
                }
            }
        }
        return null;
    }

    protected boolean isValidEmail(String email) {
        return email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    }

    protected String maskEmail(String email) {
        String normalized = normalizeEmail(email);
        int at = normalized.indexOf('@');
        if (at <= 0) return "";
        String local = normalized.substring(0, at);
        String domain = normalized.substring(at + 1);
        String maskedLocal = local.length() <= 2
                ? local.substring(0, 1) + "***"
                : local.substring(0, 2) + "***" + local.substring(local.length() - 1);
        return maskedLocal + "@" + domain;
    }

    protected String escapeJson(String value) {
        return trim(value).replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "\\r");
    }

    protected String slotCode(Parkingslot slot) {
        return slot == null ? "" : slot.getSlotCode();
    }

    protected String areaCode(Parkingslot slot) {
        return slot == null || slot.getAreaId() == null ? "" : slot.getAreaId().getAreaCode();
    }

    protected String vehicleTypeName(Booking booking) {
        Vehicletype type = booking == null ? null : booking.getVehicleTypeId();
        return type == null ? "" : type.getTypeName();
    }

    protected String checkInState(String status) {
        String normalized = trim(status).toLowerCase(Locale.ROOT);
        if ("occupied".equals(normalized) || "completed".equals(normalized)) {
            return "checked_in";
        }
        return "cancelled".equals(normalized) || "canceled".equals(normalized) ? "canceled" : "pending";
    }

    protected String checkOutState(String status) {
        String normalized = trim(status).toLowerCase(Locale.ROOT);
        if ("completed".equals(normalized)) {
            return "checked_out";
        }
        if ("cancelled".equals(normalized) || "canceled".equals(normalized)) {
            return "canceled";
        }
        return "occupied".equals(normalized) ? "pending" : "not_started";
    }

    /* ── Misc helpers retained for completeness ───── */

    protected String escapeJsonOrEmpty(String value) {
        return value == null ? "" : value;
    }

    protected BigDecimal decimalOrZero(String value) {
        String trimmed = trim(value);
        if (trimmed.isEmpty()) return BigDecimal.ZERO;
        try {
            return new BigDecimal(trimmed);
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    protected void sendCancellationRefundEmailIfPossible(Booking booking,
            CustomerCancellationSummary refund) {
        try {
            if (refund != null) {
                GmailNotifier.sendCancellationRefundEmail(booking,
                        refund.getRefundAmount(), refund.getRefundPercentage() / 100.0d);
            }
        } catch (Exception ignored) {
            log("Unable to send cancellation refund email");
        }
    }

    protected void sendTrackOtp(String email, String name, String otp) {
        log("[DEVELOPMENT] Booking track OTP for " + email + " is: " + otp);
        System.out.println("[DEVELOPMENT] Booking track OTP for " + email + " is: " + otp);
        GmailNotifier.sendBookingTrackOtp(email, name, otp);
    }

    protected OtpStore.VerifyResult verifyTrackOtp(String email, String otp) {
        return OtpStore.verify(trackOtpKey(email), otp);
    }

    protected void storeTrackOtp(String email, String otp) {
        OtpStore.store(trackOtpKey(email), otp, TRACK_OTP_EXPIRY_SECONDS);
    }
}
