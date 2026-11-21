package controller.booking;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import com.google.gson.JsonObject;

import controller.BaseHttpServlet;
import controller.payment.PaymentSupport;
import dto.Booking;
import utils.GmailNotifier;
import utils.JsonResponse;
import utils.OtpStore;

/**
 * Public guest booking tracking &amp; self-service cancellation endpoints:
 * <ul>
 *   <li>{@code POST /api/v1/public/bookings/tracking/otp} — send lookup OTP (with guest CAPTCHA)</li>
 *   <li>{@code POST /api/v1/public/bookings/tracking/verify} — verify OTP and return matching bookings</li>
 *   <li>{@code POST /api/v1/public/bookings/{id}/cancel} — guest self-service cancellation</li>
 * </ul>
 */
@WebServlet(name = "BookingTrackController", urlPatterns = {
        "/api/v1/public/bookings/tracking/otp",
        "/api/v1/public/bookings/tracking/verify",
        "/api/v1/public/bookings/*" })
public class BookingTrackController extends BookingBaseServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                "Please request and verify an email OTP before viewing bookings.");
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        try {
            String servletPath = request.getServletPath();
            if ("/api/v1/public/bookings/tracking/otp".equals(servletPath)) {
                handleTrackOtpRequest(request, response);
            } else if ("/api/v1/public/bookings/tracking/verify".equals(servletPath)) {
                handleTrackOtpVerify(request, response);
            } else if ("/api/v1/public/bookings".equals(servletPath)) {
                String pathInfo = trim(request.getPathInfo());
                while (pathInfo.startsWith("/")) pathInfo = pathInfo.substring(1);
                while (pathInfo.endsWith("/")) pathInfo = pathInfo.substring(0, pathInfo.length() - 1);
                String[] segs = pathInfo.isEmpty() ? new String[0] : pathInfo.split("/");
                if (segs.length == 2 && "cancel".equals(segs[1])) {
                    handleCustomerCancel(request, response, parsePositiveId(segs[0]));
                } else {
                    writeError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
                }
            } else {
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
            }
        } catch (RuntimeException exception) {
            handleServerError(response, "Unable to process booking request.", exception);
        }
    }

    private void handleTrackOtpRequest(HttpServletRequest request, HttpServletResponse response) throws IOException {
        BodyParams params = BodyParams.read(request);
        String query = trim(params.get("query"));
        if (query.isEmpty()) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Search query is required.");
            return;
        }

        // Guests (no signed-in account) must pass the math CAPTCHA before an OTP is sent.
        boolean isGuest = resolveCustomerId(request) == null;
        if (isGuest && PaymentSupport.captchaEnabled()
                && !utils.CaptchaStore.getInstance().verifyCaptcha(
                        trim(params.get("captchaToken")),
                        trim(params.get("captchaAnswer")))) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Security verification failed. Please solve the math question and try again.");
            return;
        }

        try {
            List<Booking> bookings = bookingDao.findBookingsForTracking(query);
            Booking target = firstBookingWithEmail(bookings);
            if (target == null) {
                writeError(response, HttpServletResponse.SC_NOT_FOUND,
                        "No booking with a registered email was found for this search.");
                return;
            }

            String email = normalizeEmail(target.getCustomerEmail());
            String otp = generateOtp();
            log("[DEVELOPMENT] Booking track OTP for " + email + " is: " + otp);
            System.out.println("[DEVELOPMENT] Booking track OTP for " + email + " is: " + otp);

            OtpStore.store(trackOtpKey(email), otp, TRACK_OTP_EXPIRY_SECONDS);
            final String recipientEmail = email;
            final String customerName = target.getCustomerName();
            final String otpCode = otp;
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        GmailNotifier.sendBookingTrackOtp(recipientEmail, customerName, otpCode);
                    } catch (Exception ignored) {
                        log("Failed to send booking tracking OTP email for " + recipientEmail, ignored);
                    }
                }
            }, "booking-track-otp-" + recipientEmail).start();

            JsonResponse.ok(response, "maskedEmail", JsonResponse.str(maskEmail(email)), "message", "OTP sent.");
        } catch (Exception exception) {
            log("Unable to send booking tracking OTP", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to send OTP.");
        }
    }

    private void handleTrackOtpVerify(HttpServletRequest request, HttpServletResponse response) throws IOException {
        BodyParams params = BodyParams.read(request);
        String query = trim(params.get("query"));
        String otp = trim(params.get("otp")).replaceAll("[^0-9]", "");
        if (query.isEmpty() || otp.isEmpty()) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Search query and OTP are required.");
            return;
        }

        try {
            List<Booking> initialMatches = bookingDao.findBookingsForTracking(query);
            Booking target = firstBookingWithEmail(initialMatches);
            if (target == null) {
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "No booking was found for this search.");
                return;
            }

            String email = normalizeEmail(target.getCustomerEmail());
            OtpStore.VerifyResult verification = OtpStore.verify(trackOtpKey(email), otp);
            if (verification == OtpStore.VerifyResult.EXPIRED) {
                writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "OTP has expired. Please request a new one.");
                return;
            }
            if (verification != OtpStore.VerifyResult.VALID) {
                writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Incorrect OTP. Please try again.");
                return;
            }

            List<Booking> bookings = bookingDao.findBookingsForTracking(email);
            writeTrackingBookings(response, bookings, "otp");
        } catch (Exception exception) {
            log("Unable to verify booking tracking OTP", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to verify OTP.");
        }
    }

    private void handleCustomerCancel(HttpServletRequest request, HttpServletResponse response,
            Integer pathBookingId) throws IOException {
        BodyParams params = BodyParams.read(request);
        Integer bookingId = pathBookingId != null ? pathBookingId : parsePositiveId(params.get("bookingId"));
        String verification = trim(params.get("emailOrPhone"));
        if (bookingId == null || verification.isEmpty()) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Booking ID and verification value are required.");
            return;
        }

        try {
            Booking booking = bookingDao.findBookingDetails(bookingId);
            if (booking == null) {
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "Booking not found.");
                return;
            }

            boolean emailMatch = booking.getCustomerEmail() != null
                    && trim(booking.getCustomerEmail()).equalsIgnoreCase(verification);
            String verificationPlate = verification.replaceAll("[^A-Za-z0-9]", "").toUpperCase(Locale.ROOT);
            String bookingPlate = trim(booking.getLicensePlate()).replaceAll("[^A-Za-z0-9]", "").toUpperCase(Locale.ROOT);
            boolean plateMatch = !verificationPlate.isEmpty() && verificationPlate.equals(bookingPlate);
            if (!emailMatch && !plateMatch) {
                writeError(response, HttpServletResponse.SC_FORBIDDEN,
                        "Provided email or license plate does not match the booking record.");
                return;
            }

            BookingBaseServlet.executeCustomerCancellation(bookingDao, booking, response);
        } catch (Exception exception) {
            handleServerError(response, "Unable to cancel booking.", exception);
        }
    }

    /** Lightweight body reader supporting both JSON and URL-encoded form parameters. */
    private static final class BodyParams {
        private final HttpServletRequest request;
        private final JsonObject json;
        private final Map<String, String> form;

        private BodyParams(HttpServletRequest request, JsonObject json, Map<String, String> form) {
            this.request = request;
            this.json = json;
            this.form = form;
        }

        private static BodyParams read(HttpServletRequest req) throws IOException {
            String raw = BaseHttpServletSupport.readRaw(req);
            JsonObject json = raw.trim().startsWith("{") ? JsonResponse.parseObject(raw.trim()) : null;
            Map<String, String> form = BaseHttpServletSupport.parseForm(raw);
            return new BodyParams(req, json, form);
        }

        private String get(String key) {
            if (json != null && json.has(key) && !json.get(key).isJsonNull()) {
                return json.get(key).getAsString();
            }
            if (form != null && form.containsKey(key)) {
                return form.get(key);
            }
            return request.getParameter(key);
        }
    }

    private static final class BaseHttpServletSupport extends BaseHttpServlet {
        @Override protected String getAllowedMethods() { return "GET, POST, OPTIONS"; }
        private static String readRaw(HttpServletRequest req) throws IOException {
            return new BaseHttpServletSupport().readBody(req);
        }
        private static Map<String, String> parseForm(String raw) {
            return new BaseHttpServletSupport().parseFormBody(raw);
        }
    }
}
