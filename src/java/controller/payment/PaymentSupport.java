package controller.payment;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.Date;

import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dao.BookingJpaController;
import dao.BlacklistJpaController;
import dao.CustomerJpaController;
import dao.MonthlyPassJpaController;
import dao.ParkingslotJpaController;
import dao.PricingrulesJpaController;
import dao.SlotholdJpaController;
import dao.TicketJpaController;
import dao.TicketJpaController.TicketView;
import dto.Booking;
import dto.MonthlyPass;
import utils.CustomerSessionManager;
import utils.JpaFactory;

/**
 * Stateless shared helpers for the single-purpose payment servlets.
 * Holds no request state and performs no action dispatching.
 */
public final class PaymentSupport {

    private PaymentSupport() {
    }

    public static final int SLOT_HOLD_MINUTES = 10;
    public static final boolean USE_MOCK_VNPAY = true;

    public static BookingJpaController bookingDao() { return JpaFactory.getBookingController(); }
    public static BlacklistJpaController blacklistDao() { return JpaFactory.getBlacklistController(); }
    public static CustomerJpaController customerDao() { return JpaFactory.getCustomerController(); }
    public static MonthlyPassJpaController monthlyPassDao() { return JpaFactory.getMonthlyPassController(); }
    public static TicketJpaController ticketDao() { return JpaFactory.getTicketController(); }
    public static PricingrulesJpaController pricingDao() { return JpaFactory.getPricingrulesController(); }
    public static ParkingslotJpaController slotDao() { return JpaFactory.getParkingslotController(); }
    public static SlotholdJpaController holdDao() { return JpaFactory.getSlotholdController(); }
    public static CustomerSessionManager customerSessions() { return CustomerSessionManager.getInstance(); }

    public static int getBookingLeadMinutes() {
        try {
            int lead = Integer.parseInt(
                    JpaFactory.getSystemConfigController().getValue("BOOKING_LEAD_MINUTES"));
            int buffer = Integer.parseInt(
                    JpaFactory.getSystemConfigController().getValue("BOOKING_UI_BUFFER_MINUTES"));
            return Math.max(1, lead + buffer);
        } catch (Exception e) {
            return 15;
        }
    }

    public static boolean isRealVnpayEnabled() {
        return true;
    }

    public static int readAutoPickSlotCount() {
        try {
            String value = JpaFactory.getSystemConfigController().getValue("AUTO_PICK_SLOT_COUNT");
            if (value != null && !value.trim().isEmpty()) {
                return Math.max(1, Integer.parseInt(value.trim()));
            }
        } catch (Exception ignored) {
            // fallback below
        }
        return 5;
    }

    public static boolean captchaEnabled() {
        try {
            String val = JpaFactory.getSystemConfigController().getValue("CAPTCHA_ENABLED");
            if (val != null) {
                return Boolean.parseBoolean(val.trim());
            }
        } catch (Exception e) {
            // fallback
        }
        return true;
    }

    public static boolean isRateLimitedPaymentAction(String pathInfo, HttpServletRequest request) {
        if (!"/create".equals(pathInfo) && !"/confirm".equals(pathInfo) && !"/cancel".equals(pathInfo)) {
            return false;
        }
        return utils.RateLimiter.getInstance().isRateLimited(
                getClientIp(request),
                request.getParameter("customerEmail"),
                request.getParameter("customerPhone"));
    }

    public static void prepareJson(HttpServletResponse response) {
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Access-Control-Allow-Origin", "*");
    }

    public static void writeError(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.getWriter().write("{\"success\":false,\"message\":\"" + escapeJson(message) + "\"}");
    }

    public static String escapeJson(String value) {
        return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\r", "\\r").replace("\n", "\\n");
    }

    public static boolean isVNPay(String paymentMethod) {
        return "VNPay".equalsIgnoreCase(paymentMethod) || "VNPay_Sandbox".equalsIgnoreCase(paymentMethod);
    }

    public static boolean blank(String value) { return value == null || value.trim().isEmpty(); }
    public static String trim(String value) { return value == null ? null : value.trim(); }
    public static String defaultValue(String value, String fallback) { return blank(value) ? fallback : value.trim(); }

    public static boolean samePhone(String first, String second) {
        if (blank(first) || blank(second)) return false;
        return first.replaceAll("[^0-9]", "").equals(second.replaceAll("[^0-9]", ""));
    }

    public static Integer parseInteger(String value) {
        try {
            return blank(value) ? null : Integer.valueOf(value.trim());
        } catch (Exception e) {
            return null;
        }
    }

    public static long parseLong(String value, long fallback) {
        try {
            return Long.parseLong(value);
        } catch (Exception e) {
            return fallback;
        }
    }

    public static String urlEncode(String value) throws IOException {
        return URLEncoder.encode(value, StandardCharsets.UTF_8.name());
    }

    public static String buildReturnUrl(HttpServletRequest request) {
        StringBuilder url = new StringBuilder();
        url.append(request.getScheme()).append("://").append(request.getServerName());
        int port = request.getServerPort();
        if (port > 0 && port != 80 && port != 443) url.append(":").append(port);
        return url.append(request.getContextPath()).append("/api/v1/payment/return").toString();
    }

    public static String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (blank(ip)) ip = request.getHeader("X-Real-IP");
        if (blank(ip)) ip = request.getRemoteAddr();
        if (blank(ip) || "0:0:0:0:0:0:0:1".equals(ip) || "::1".equals(ip)) return "127.0.0.1";
        int comma = ip.indexOf(',');
        return (comma >= 0 ? ip.substring(0, comma) : ip).trim();
    }

    public static String getFrontendUrl() {
        try {
            String url = JpaFactory.getSystemConfigController().getValue("FRONTEND_URL");
            if (url != null && !url.trim().isEmpty()) {
                return url.trim();
            }
        } catch (Exception e) {
            // fallback to default
        }
        return "http://localhost:5173";
    }

    public static Date parseDate(String value) {
        LocalDateTime local = parseDateTimeSafely(value);
        return Date.from(local.atZone(ZoneId.systemDefault()).toInstant());
    }

    public static Date optionalDate(String value) {
        return blank(value) ? null : parseDate(value);
    }

    public static LocalDateTime parseDateTimeSafely(String value) {
        if (blank(value)) throw new DateTimeParseException("Missing date", "", 0);
        return LocalDateTime.parse(value.trim().replace(" ", "T").replaceAll("\\.\\d+$", ""));
    }

    public static String ticketJson(TicketView ticket) {
        return "{\"success\":true,\"ticketId\":" + ticket.getTicketId()
                + ",\"bookingId\":" + ticket.getBookingId()
                + ",\"qrText\":\"" + escapeJson(ticket.getQrText())
                + "\",\"slot\":\"" + escapeJson(ticket.getSlotCode())
                + "\",\"status\":\"" + escapeJson(ticket.getStatus()) + "\"}";
    }

    public static PricingrulesJpaController.FeeBreakdown calculateQuote(
            int vehicleTypeId, Date arrival, Date departure) {
        return pricingDao().calculateFee(vehicleTypeId, arrival, departure, null,
                JpaFactory.getSystemConfigController());
    }

    public static long calculateAmount(int vehicleTypeId, Date arrival, Date departure) {
        return calculateQuote(vehicleTypeId, arrival, departure).finalAmount.longValue();
    }

    public static long calculateAmount(Booking booking) {
        return calculateAmount(booking.getVehicleTypeId().getVehicleTypeId(),
                booking.getTargetTime(), booking.getDepartureTime());
    }

    public static String buildMockPaymentUrl(long amount, String txnRef, String customerName) throws IOException {
        return "/customer/mock-vnpay?amount=" + amount
                + "&txnRef=" + txnRef + "&customerName=" + urlEncode(customerName);
    }

    public static MonthlyPass findEligibleMonthlyPass(Integer customerId, String licensePlate,
            Integer vehicleTypeId, Date arrival, Date departure) {
        if (customerId == null || vehicleTypeId == null || arrival == null || departure == null) {
            return null;
        }
        MonthlyPass pass = monthlyPassDao().findActiveByLicensePlate(licensePlate);
        if (pass == null || pass.getCustomer() == null || pass.getVehicleType() == null
                || pass.getStartDate() == null || pass.getEndDate() == null) {
            return null;
        }
        if (!customerId.equals(pass.getCustomer().getCustomerId())
                || !vehicleTypeId.equals(pass.getVehicleType().getVehicleTypeId())) {
            return null;
        }
        return pass.getStartDate().after(arrival) || pass.getEndDate().before(departure) ? null : pass;
    }

    public static void sendConfirmationEmailAsync(final int bookingId, final TicketView ticket, final long amount) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    dto.Booking details = bookingDao().findBookingDetails(bookingId);
                    if (details != null) {
                        utils.GmailNotifier.sendBookingConfirmation(details, ticket, amount);
                    }
                } catch (Exception e) {
                    java.util.logging.Logger.getLogger(PaymentSupport.class.getName())
                            .log(java.util.logging.Level.SEVERE,
                                    "Failed to send email confirmation: " + e.getMessage(), e);
                }
            }
        }).start();
    }

    public static Integer resolveCustomerId(HttpServletRequest request) {
        String authorization = request.getHeader("Authorization");
        if (authorization != null && authorization.startsWith("Bearer ")) {
            String token = authorization.substring(7).trim();
            Integer customerId = customerSessions().getCustomerIdByToken(token);
            if (customerId != null) {
                customerSessions().touchToken(token);
                return customerId;
            }
        }

        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if ("SP_CUST_AUTH".equals(cookie.getName())) {
                    String token = cookie.getValue();
                    Integer customerId = customerSessions().getCustomerIdByToken(token);
                    if (customerId != null) {
                        customerSessions().touchToken(token);
                        return customerId;
                    }
                }
            }
        }
        return null;
    }
}
