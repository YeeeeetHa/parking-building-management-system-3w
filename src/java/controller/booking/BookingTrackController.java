package controller.booking;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dao.BookingJpaController.BookingOperationResult;
import dao.BookingJpaController.CustomerCancellationSummary;
import dto.Booking;
import dto.Customer;
import utils.GmailNotifier;
import utils.OtpStore;

/**
 * Public and customer-facing booking tracking endpoints:
 * <ul>
 *   <li>GET  /api/v1/bookings/track           — OTP guidance</li>
 *   <li>POST /api/v1/bookings/track/account    — signed-in customer's bookings</li>
 *   <li>POST /api/v1/bookings/track/request-otp — send a lookup OTP</li>
 *   <li>POST /api/v1/bookings/track/verify     — verify OTP and return bookings</li>
 *   <li>POST /api/v1/bookings/customer-cancel  — self-service cancellation</li>
 * </ul>
 */
@WebServlet(name = "BookingTrackController", urlPatterns = {
        "/api/v1/bookings/track",
        "/api/v1/bookings/track/account",
        "/api/v1/bookings/track/request-otp",
        "/api/v1/bookings/track/verify",
        "/api/v1/bookings/customer-cancel" })
public class BookingTrackController extends BookingBaseServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                "Please request and verify an email OTP before viewing bookings.");
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        try {
            String servletPath = request.getServletPath();
            if ("/api/v1/bookings/track/account".equals(servletPath)) {
                handleAccountTrack(request, response);
            } else if ("/api/v1/bookings/track/request-otp".equals(servletPath)) {
                handleTrackOtpRequest(request, response);
            } else if ("/api/v1/bookings/track/verify".equals(servletPath)) {
                handleTrackOtpVerify(request, response);
            } else if ("/api/v1/bookings/customer-cancel".equals(servletPath)) {
                handleCustomerCancel(request, response);
            } else {
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
            }
        } catch (RuntimeException exception) {
            handleServerError(response, "Unable to process booking request.", exception);
        }
    }

    private void handleAccountTrack(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Integer customerId = resolveCustomerId(request);
        if (customerId == null) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Customer sign-in is required.");
            return;
        }

        String query = trim(request.getParameter("query"));
        if (query.isEmpty()) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Search query is required.");
            return;
        }

        try {
            Customer customer = customerDao.findCustomer(customerId);
            if (customer == null) {
                writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Customer account was not found.");
                return;
            }

            List<Booking> accountBookings = bookingDao.findBookingsForCustomerAccount(
                    customerId, customer.getEmail(), customer.getPhone());
            boolean contactMatch = isAccountContact(query, customer);
            String queryPlate = normalizePlate(query);
            boolean plateMatch = !queryPlate.isEmpty()
                    && (hasBookingPlate(accountBookings, queryPlate)
                    || hasRegisteredPlate(customerId, queryPlate)
                    || hasMonthlyPassPlate(customerId, queryPlate));

            if (!contactMatch && !plateMatch) {
                writeError(response, HttpServletResponse.SC_FORBIDDEN,
                        "This search value does not belong to the signed-in account.");
                return;
            }

            List<Booking> visibleBookings = accountBookings;
            if (!contactMatch) {
                visibleBookings = new ArrayList<Booking>();
                for (Booking booking : accountBookings) {
                    if (queryPlate.equals(normalizePlate(booking.getLicensePlate()))) {
                        visibleBookings.add(booking);
                    }
                }
            }
            writeTrackingBookings(response, visibleBookings, "account");
        } catch (Exception exception) {
            log("Unable to track authenticated customer bookings", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to track bookings.");
        }
    }

    private void handleTrackOtpRequest(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String query = trim(request.getParameter("query"));
        if (query.isEmpty()) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Search query is required.");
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

            if (!GmailNotifier.sendBookingTrackOtp(email, target.getCustomerName(), otp)) {
                writeError(response, HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                        "OTP email could not be sent. Check SMTP configuration and try again.");
                return;
            }

            OtpStore.store(trackOtpKey(email), otp, TRACK_OTP_EXPIRY_SECONDS);
            response.getWriter().write("{\"success\":true,\"maskedEmail\":\"" + escapeJson(maskEmail(email))
                    + "\",\"message\":\"OTP sent.\"}");
        } catch (Exception exception) {
            log("Unable to send booking tracking OTP", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to send OTP.");
        }
    }

    private void handleTrackOtpVerify(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String query = trim(request.getParameter("query"));
        String otp = trim(request.getParameter("otp")).replaceAll("[^0-9]", "");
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

    private void handleCustomerCancel(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Integer bookingId = parsePositiveId(request.getParameter("bookingId"));
        String verification = trim(request.getParameter("emailOrPhone"));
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

            String bookingStatus = trim(booking.getStatus()).toLowerCase();
            boolean cancellable = "active".equals(bookingStatus) || "confirmed".equals(bookingStatus)
                    || "pending-approval".equals(bookingStatus) || "needs-review".equals(bookingStatus);
            if (!cancellable) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Booking is not active and cannot be cancelled.");
                return;
            }

            boolean emailMatch = booking.getCustomerEmail() != null
                    && trim(booking.getCustomerEmail()).equalsIgnoreCase(verification);
            String verificationDigits = verification.replaceAll("[^0-9]", "");
            String bookingPhoneDigits = trim(booking.getCustomerPhone()).replaceAll("[^0-9]", "");
            boolean phoneMatch = !verificationDigits.isEmpty() && verificationDigits.equals(bookingPhoneDigits);
            String verificationPlate = verification.replaceAll("[^A-Za-z0-9]", "").toUpperCase();
            String bookingPlate = trim(booking.getLicensePlate()).replaceAll("[^A-Za-z0-9]", "").toUpperCase();
            boolean plateMatch = !verificationPlate.isEmpty() && verificationPlate.equals(bookingPlate);
            if (!emailMatch && !phoneMatch && !plateMatch) {
                writeError(response, HttpServletResponse.SC_FORBIDDEN,
                        "Provided email, phone number, or license plate does not match the booking record.");
                return;
            }

            Date targetTime = booking.getTargetTime();
            Date now = new Date();
            if (targetTime == null) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Booking arrival time is unavailable.");
                return;
            }
            if (!targetTime.after(now)) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Cannot cancel a booking that has already started.");
                return;
            }

            long diffMs = targetTime.getTime() - now.getTime();
            double refundPct = diffMs >= 24L * 60L * 60L * 1000L ? 1.0 : 0.75;

            BookingOperationResult result = bookingDao.customerCancel(bookingId, refundPct);
            if (!result.isSuccess()) {
                writeOperationError(response, result);
                return;
            }

            CustomerCancellationSummary refund = result.getPreviousValue() instanceof CustomerCancellationSummary
                    ? (CustomerCancellationSummary) result.getPreviousValue()
                    : new CustomerCancellationSummary(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                            (int) Math.round(refundPct * 100), "not_applicable");
            boolean emailSent = GmailNotifier.sendCancellationRefundEmail(booking,
                    refund.getRefundAmount(), refund.getRefundPercentage() / 100.0d);

            response.getWriter().write("{\"success\":true,\"refundPercentage\":" + refund.getRefundPercentage()
                    + ",\"originalAmount\":" + refund.getOriginalAmount()
                    + ",\"refundAmount\":" + refund.getRefundAmount()
                    + ",\"retainedAmount\":" + refund.getRetainedAmount()
                    + ",\"refundStatus\":\"" + escapeJson(refund.getRefundStatus()) + "\""
                    + ",\"emailSent\":" + emailSent
                    + ",\"message\":\"Booking cancelled successfully.\"}");
        } catch (Exception exception) {
            handleServerError(response, "Unable to cancel booking.", exception);
        }
    }
}
