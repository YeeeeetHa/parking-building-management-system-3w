package controller.booking;

import dao.StaffJpaController;
import dao.SystemConfigJpaController;
import java.io.IOException;
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
import utils.GmailNotifier;
import utils.SessionManager;
import dto.Booking;
import dto.Customer;
import dto.MonthlyPass;
import dto.Parkingslot;
import dto.Ticket;
import dto.Vehicle;
import dto.Vehicletype;

import utils.AuthUtils;
import utils.JpaFactory;
import utils.JsonResponse;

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

    protected final BookingJpaController bookingDao = JpaFactory.get(BookingJpaController.class);
    protected final CustomerJpaController customerDao = JpaFactory.get(CustomerJpaController.class);
    protected final MonthlyPassJpaController monthlyPassDao = JpaFactory.get(MonthlyPassJpaController.class);
    protected final VehicleJpaController vehicleDao = JpaFactory.get(VehicleJpaController.class);
    protected final TicketJpaController ticketDao = JpaFactory.get(TicketJpaController.class);
    protected final AuditlogJpaController auditLogDao = JpaFactory.get(AuditlogJpaController.class);
    protected final CustomerSessionManager customerSessionDao = CustomerSessionManager.getInstance();

    /* SessionManager uses the JPA-backed StaffJpaController for role lookups
       while maintaining the same in-memory token registry. */
    protected final SessionManager sessionDao = new SessionManager(JpaFactory.get(StaffJpaController.class));

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization, Idempotency-Key");
        response.setStatus(HttpServletResponse.SC_OK);
    }

    /* ── Authorization helpers ─────────────────────── */

    protected String requireOps(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return AuthUtils.requireRole(request, response, sessionDao, "admin", "manager", "staff", "attendant");
    }

    /**
     * Authorizes staff who may check vehicles in, out, or relocate them.
     * Attendants are included as the on-the-ground operators.
     */
    protected String requireManualOps(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return AuthUtils.requireRole(request, response, sessionDao, "admin", "manager", "staff", "attendant");
    }

    protected String requireManager(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return AuthUtils.requireRole(request, response, sessionDao, "admin", "manager");
    }

    protected String requireAdmin(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return AuthUtils.requireRole(request, response, sessionDao, "admin", "manager");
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
                    "SELECT t FROM Ticket t WHERE t.booking.bookingId = :bookingId ORDER BY t.ticketId DESC",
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

    protected Map<String, Object> fullBookingMap(Booking booking) {
        if (booking == null) return null;
        return JsonResponse.obj(
                "bookingId", booking.getBookingId(),
                "customerId", booking.getCustomer() == null ? null : booking.getCustomer().getCustomerId(),
                "customerName", JsonResponse.str(booking.getCustomerName()),
                "customerEmail", JsonResponse.str(booking.getCustomerEmail()),
                "licensePlate", JsonResponse.str(booking.getLicensePlate()),
                "vehicleTypeId", booking.getVehicleTypeId() == null ? null : booking.getVehicleTypeId().getVehicleTypeId(),
                "vehicleTypeName", vehicleTypeName(booking),
                "slotId", booking.getSlotId() == null ? null : booking.getSlotId().getSlotId(),
                "slotCode", slotCode(booking.getSlotId()),
                "areaCode", areaCode(booking.getSlotId()),
                "targetTime", formatDate(booking.getTargetTime()),
                "departureTime", formatDate(booking.getDepartureTime()),
                "overstayMinutes", Integer.valueOf(booking.getOverstayMinutes()),
                "overstayPenalty", booking.getOverstayPenalty(),
                "createdAt", formatDate(booking.getCreatedAt()),
                "status", JsonResponse.str(booking.getStatus()),
                "paymentMethod", JsonResponse.str(booking.getPaymentMethod()),
                "cancellationReason", JsonResponse.str(booking.getCancellationReason()),
                "editReason", JsonResponse.str(booking.getEditReason()),
                "bookingType", resolveBookingType(booking),
                "sourceType", booking.getSourceType() != null ? booking.getSourceType() : "ONLINE");
    }

    protected Map<String, Object> trackingBookingMap(Booking booking) {
        if (booking == null) return null;
        CustomerCancellationSummary refund = bookingDao.findCustomerCancellationSummary(booking.getBookingId());
        return JsonResponse.obj(
                "bookingId", booking.getBookingId(),
                "customerName", JsonResponse.str(booking.getCustomerName()),
                "customerEmail", JsonResponse.str(booking.getCustomerEmail()),
                "licensePlate", JsonResponse.str(booking.getLicensePlate()),
                "vehicleTypeName", vehicleTypeName(booking),
                "slotCode", slotCode(booking.getSlotId()),
                "areaCode", areaCode(booking.getSlotId()),
                "targetTime", formatDate(booking.getTargetTime()),
                "departureTime", formatDate(booking.getDepartureTime()),
                "overstayPenalty", booking.getOverstayPenalty(),
                "createdAt", formatDate(booking.getCreatedAt()),
                "status", JsonResponse.str(booking.getStatus()),
                "paymentMethod", JsonResponse.str(booking.getPaymentMethod()),
                "cancellationReason", JsonResponse.str(booking.getCancellationReason()),
                "originalAmount", refund == null ? null : refund.getOriginalAmount(),
                "refundAmount", refund == null ? null : refund.getRefundAmount(),
                "retainedAmount", refund == null ? null : refund.getRetainedAmount(),
                "refundPercentage", refund == null ? null : Integer.valueOf(refund.getRefundPercentage()),
                "refundStatus", refund == null ? "" : JsonResponse.str(refund.getRefundStatus()),
                "bookingType", resolveBookingType(booking),
                "sourceType", booking.getSourceType() != null ? booking.getSourceType() : "ONLINE");
    }

    protected Map<String, Object> attendantBookingMap(Booking booking) {
        if (booking == null) return null;
        return JsonResponse.obj(
                "bookingId", booking.getBookingId(),
                "vehiclePlate", JsonResponse.str(booking.getLicensePlate()),
                "bookingStatus", JsonResponse.str(booking.getStatus()),
                "checkInState", checkInState(booking.getStatus()),
                "checkOutState", checkOutState(booking.getStatus()),
                "bookingType", resolveBookingType(booking));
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

    protected void writeTrackingBookings(HttpServletResponse response, List<Booking> bookings,
            String verification) throws IOException {
        JsonResponse.ok(response,
                "verification", JsonResponse.str(verification),
                "bookings", JsonResponse.mapList(bookings, this::trackingBookingMap));
    }

    /* ── Response helpers ─────────────────────────── */

    protected void prepareJson(HttpServletResponse response) {
        JsonResponse.prepare(response);
    }

    protected void writeError(HttpServletResponse response, int status, String message) throws IOException {
        JsonResponse.error(response, status, message);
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
        return JsonResponse.fmtDate(value, DATE_PATTERN);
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

    protected String normalizePlate(String plate) {
        return trim(plate).replaceAll("[^A-Za-z0-9]", "").toUpperCase(Locale.ROOT);
    }

    protected boolean isAccountContact(String query, Customer customer) {
        boolean emailMatch = !normalizeEmail(query).isEmpty()
                && normalizeEmail(query).equals(normalizeEmail(customer.getEmail()));
        return emailMatch;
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

    protected String slotCode(Parkingslot slot) {
        return slot == null ? "" : JsonResponse.str(slot.getSlotCode());
    }

    protected String areaCode(Parkingslot slot) {
        return slot == null || slot.getAreaId() == null ? "" : JsonResponse.str(slot.getAreaId().getAreaCode());
    }

    protected String vehicleTypeName(Booking booking) {
        Vehicletype type = booking == null ? null : booking.getVehicleTypeId();
        return type == null ? "" : JsonResponse.str(type.getTypeName());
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

    /**
     * Serializes a booking record using the customer tracking projection (with refund summary).
     */
    public static Map<String, Object> serializeTrackingBooking(BookingJpaController dao, Booking booking) {
        if (booking == null) {
            return null;
        }
        CustomerCancellationSummary refund = dao.findCustomerCancellationSummary(booking.getBookingId());
        String source = booking.getSourceType();
        String bookingType = "GUEST";
        if (source != null && !source.trim().isEmpty()) {
            String clean = source.trim().toUpperCase(Locale.ROOT);
            if ("MONTHLY_PASS".equals(clean) || "ACCOUNT_LINKED".equals(clean)
                    || "WALK_IN".equals(clean) || "GUEST".equals(clean)) {
                bookingType = clean;
            } else if ("STAFF".equals(clean) || "WALKIN".equals(clean)) {
                bookingType = "WALK_IN";
            }
        } else if (booking.getCustomer() != null) {
            bookingType = "ACCOUNT_LINKED";
        } else if (booking.getCreatedByStaff() != null) {
            bookingType = "WALK_IN";
        }
        Parkingslot slot = booking.getSlotId();
        Vehicletype type = booking.getVehicleTypeId();
        return JsonResponse.obj(
                "bookingId", booking.getBookingId(),
                "customerName", JsonResponse.str(booking.getCustomerName()),
                "customerEmail", JsonResponse.str(booking.getCustomerEmail()),
                "licensePlate", JsonResponse.str(booking.getLicensePlate()),
                "vehicleTypeName", JsonResponse.str(type == null ? "" : type.getTypeName()),
                "slotCode", JsonResponse.str(slot == null ? "" : slot.getSlotCode()),
                "areaCode", JsonResponse.str(slot == null || slot.getAreaId() == null ? "" : slot.getAreaId().getAreaCode()),
                "targetTime", JsonResponse.fmtDate(booking.getTargetTime(), DATE_PATTERN),
                "departureTime", JsonResponse.fmtDate(booking.getDepartureTime(), DATE_PATTERN),
                "overstayPenalty", booking.getOverstayPenalty(),
                "createdAt", JsonResponse.fmtDate(booking.getCreatedAt(), DATE_PATTERN),
                "status", JsonResponse.str(booking.getStatus()),
                "paymentMethod", JsonResponse.str(booking.getPaymentMethod()),
                "cancellationReason", JsonResponse.str(booking.getCancellationReason()),
                "originalAmount", refund == null ? null : refund.getOriginalAmount(),
                "refundAmount", refund == null ? null : refund.getRefundAmount(),
                "retainedAmount", refund == null ? null : refund.getRetainedAmount(),
                "refundPercentage", refund == null ? null : Integer.valueOf(refund.getRefundPercentage()),
                "refundStatus", refund == null ? "" : JsonResponse.str(refund.getRefundStatus()),
                "bookingType", bookingType,
                "sourceType", booking.getSourceType() != null ? booking.getSourceType() : "ONLINE");
    }

    /**
     * Reads an integer refund policy value from SystemConfig, clamped to {@code [min, max]}.
     */
    public static int readRefundPolicyConfig(String key, int fallback, int min, int max) {
        try {
            String raw = JpaFactory.get(SystemConfigJpaController.class).getValue(key);
            if (raw == null) {
                return fallback;
            }
            int value = Integer.parseInt(raw.trim());
            return Math.max(min, Math.min(max, value));
        } catch (Exception ignored) {
            return fallback;
        }
    }

    /**
     * Validates timing &amp; policy tier, cancels {@code booking}, sends confirmation email, and writes JSON.
     */
    public static void executeCustomerCancellation(BookingJpaController dao, Booking booking,
            HttpServletResponse response) throws IOException {
        Integer bookingId = booking.getBookingId();
        String bookingStatus = booking.getStatus() == null ? "" : booking.getStatus().trim().toLowerCase(Locale.ROOT);
        boolean cancellable = "active".equals(bookingStatus) || "confirmed".equals(bookingStatus)
                || "pending-approval".equals(bookingStatus) || "needs-review".equals(bookingStatus);
        if (!cancellable) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Booking is not active and cannot be cancelled.");
            return;
        }

        Date targetTime = booking.getTargetTime();
        Date now = new Date();
        if (targetTime == null) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Booking arrival time is unavailable.");
            return;
        }
        if (!targetTime.after(now)) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Cannot cancel a booking that has already started.");
            return;
        }

        long diffMs = targetTime.getTime() - now.getTime();
        int fullRefundHours = readRefundPolicyConfig("REFUND_FULL_REFUND_HOURS", 24, 0, 720);
        int fullPercent = readRefundPolicyConfig("REFUND_FULL_PERCENT", 100, 0, 100);
        int partialPercent = readRefundPolicyConfig("REFUND_PARTIAL_PERCENT", 75, 0, 100);
        long thresholdMs = fullRefundHours * 60L * 60L * 1000L;
        int refundPercent = diffMs >= thresholdMs ? fullPercent : partialPercent;
        double refundPct = refundPercent / 100.0d;

        BookingOperationResult result = dao.customerCancel(bookingId.intValue(), refundPct);
        if (!result.isSuccess()) {
            int status = "SLOT_UNAVAILABLE".equals(result.getCode()) || "SLOT_CONFLICT".equals(result.getCode())
                    ? HttpServletResponse.SC_CONFLICT : HttpServletResponse.SC_BAD_REQUEST;
            JsonResponse.error(response, status, result.getMessage());
            return;
        }

        CustomerCancellationSummary refund = result.getPreviousValue() instanceof CustomerCancellationSummary
                ? (CustomerCancellationSummary) result.getPreviousValue()
                : new CustomerCancellationSummary(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                        (int) Math.round(refundPct * 100), "not_applicable");
        boolean emailSent = GmailNotifier.sendCancellationRefundEmail(booking,
                refund.getRefundAmount(), refund.getRefundPercentage() / 100.0d);

        JsonResponse.ok(response,
                "refundPercentage", Integer.valueOf(refund.getRefundPercentage()),
                "originalAmount", refund.getOriginalAmount(),
                "refundAmount", refund.getRefundAmount(),
                "retainedAmount", refund.getRetainedAmount(),
                "refundStatus", JsonResponse.str(refund.getRefundStatus()),
                "emailSent", Boolean.valueOf(emailSent),
                "message", "Booking cancelled successfully.");
    }
}
