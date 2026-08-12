package controller;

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
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dao.AuditlogJpaController;
import dao.BookingJpaController;
import dao.BookingJpaController.BookingOperationResult;
import dao.BookingJpaController.CustomerCancellationSummary;
import dao.CustomerJpaController;
import dao.MonthlyPassJpaController;
import dao.VehicleJpaController;
import utils.CustomerSessionManager;
import utils.SessionManager;
import dto.Booking;
import dto.Customer;
import dto.MonthlyPass;
import dto.Parkingslot;
import dto.Vehicle;
import dto.Vehicletype;

import utils.AuthUtils;
import utils.InputValidator;
import utils.JpaFactory;

/**
 * Manages staff booking operations and public customer booking tracking.
 *
 * <p>Endpoints:
 * <ul>
 *   <li>GET /api/v1/bookings/list - returns the staff booking ledger</li>
 *   <li>POST /api/v1/bookings/track/account - returns the signed-in customer's own bookings</li>
 *   <li>POST /api/v1/bookings/track/request-otp - sends a booking lookup OTP</li>
 *   <li>POST /api/v1/bookings/track/verify - returns bookings after OTP verification</li>
 *   <li>POST /api/v1/bookings/checkin, /checkout, /relocate, and /approve</li>
 *   <li>POST /api/v1/bookings/approve-vehicle-change and /approve-vehicle-type-change</li>
 *   <li>PUT /api/v1/bookings/edit</li>
 *   <li>DELETE /api/v1/bookings/cancel and /remove</li>
 * </ul></p>
 *
 * @author SmartParking Team
 */
@WebServlet(name = "BookingAPIController", urlPatterns = { "/api/v1/bookings/*" })
public class BookingAPIController extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final String PATH_TRACK = "/track";
    private static final String PATH_TRACK_ACCOUNT = "/track/account";
    private static final String PATH_TRACK_REQUEST_OTP = "/track/request-otp";
    private static final String PATH_TRACK_VERIFY = "/track/verify";
    private static final String PATH_LIST = "/list";
    private static final String PATH_CHECK_IN = "/checkin";
    private static final String PATH_CHECK_OUT = "/checkout";
    private static final String PATH_RELOCATE = "/relocate";
    private static final String PATH_APPROVE = "/approve";
    private static final String PATH_APPROVE_VEHICLE_CHANGE = "/approve-vehicle-change";
    private static final String PATH_APPROVE_VEHICLE_TYPE_CHANGE = "/approve-vehicle-type-change";
    private static final String PATH_CANCEL = "/cancel";
    private static final String PATH_REMOVE = "/remove";
    private static final String PATH_EDIT = "/edit";
    private static final String PATH_RESCHEDULE = "/reschedule";
    private static final String DATE_PATTERN = "yyyy-MM-dd'T'HH:mm:ss";
    private static final int TRACK_OTP_EXPIRY_SECONDS = 300;
    private static final SecureRandom OTP_RANDOM = new SecureRandom();

    private final BookingJpaController bookingDao = JpaFactory.getBookingController();
    private final CustomerJpaController customerDao = JpaFactory.getCustomerController();
    private final MonthlyPassJpaController monthlyPassDao = JpaFactory.getMonthlyPassController();
    private final VehicleJpaController vehicleDao = JpaFactory.getVehicleController();
    private final AuditlogJpaController auditLogDao = JpaFactory.getAuditlogController();
    private final CustomerSessionManager customerSessionDao = CustomerSessionManager.getInstance();

    /* SessionManager uses the JPA-backed StaffJpaController for role lookups
       while maintaining the same in-memory token registry. */
    private final SessionManager sessionDao = new SessionManager(JpaFactory.getStaffController());

    // HTTP handlers

    /**
     * Routes booking ledger and public tracking GET requests.
     *
     * @param request the incoming request
     * @param response the JSON response
     * @throws ServletException if servlet processing fails
     * @throws IOException if writing the response fails
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        try {
            String pathInfo = request.getPathInfo();
            if (PATH_TRACK.equals(pathInfo)) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                        "Please request and verify an email OTP before viewing bookings.");
                return;
            }

            String token = requireOps(request, response);
            if (token == null) {
                return;
            }
            if (PATH_LIST.equals(pathInfo)) {
                handleList(response, token);
            } else {
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
            }
        } catch (RuntimeException exception) {
            handleServerError(response, "Unable to process booking request.", exception);
        }
    }

    /**
     * Routes state-changing booking POST requests.
     *
     * @param request the incoming request
     * @param response the JSON response
     * @throws ServletException if servlet processing fails
     * @throws IOException if writing the response fails
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        try {
            String pathInfo = request.getPathInfo();
            if (PATH_TRACK_ACCOUNT.equals(pathInfo)) {
                handleAccountTrack(request, response);
                return;
            }
            if (PATH_TRACK_REQUEST_OTP.equals(pathInfo)) {
                handleTrackOtpRequest(request, response);
                return;
            }
            if (PATH_TRACK_VERIFY.equals(pathInfo)) {
                handleTrackOtpVerify(request, response);
                return;
            }
            if ("/customer-cancel".equals(pathInfo)) {
                handleCustomerCancel(request, response);
                return;
            }
            boolean manualOperation = PATH_CHECK_IN.equals(pathInfo) || PATH_CHECK_OUT.equals(pathInfo);
            String token = manualOperation ? requireManualOps(request, response) : requireManager(request, response);
            if (token == null) {
                return;
            }

            if (PATH_CHECK_IN.equals(pathInfo)) {
                handleCheckIn(request, response, token);
            } else if (PATH_CHECK_OUT.equals(pathInfo)) {
                handleCheckOut(request, response, token);
            } else if (PATH_RELOCATE.equals(pathInfo)) {
                handleRelocate(request, response, token);
            } else if (PATH_APPROVE.equals(pathInfo)) {
                handleApprove(request, response, token);
            } else if (PATH_APPROVE_VEHICLE_CHANGE.equals(pathInfo)) {
                handleApproveVehicleChange(request, response, token);
            } else if (PATH_APPROVE_VEHICLE_TYPE_CHANGE.equals(pathInfo)) {
                handleApproveVehicleTypeChange(request, response, token);
            } else {
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
            }
        } catch (RuntimeException exception) {
            handleServerError(response, "Unable to process booking request.", exception);
        }
    }

    /**
     * Routes manager-only booking deletion requests.
     *
     * @param request the incoming request
     * @param response the JSON response
     * @throws ServletException if servlet processing fails
     * @throws IOException if writing the response fails
     */
    @Override
    protected void doDelete(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        try {
            String pathInfo = request.getPathInfo();
            if (PATH_CANCEL.equals(pathInfo)) {
                String token = requireManager(request, response);
                if (token == null) {
                    return;
                }
                handleCancel(request, response, token);
            } else if (PATH_REMOVE.equals(pathInfo)) {
                String token = requireAdmin(request, response);
                if (token == null) {
                    return;
                }
                handleRemove(request, response, token);
            } else {
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
            }
        } catch (RuntimeException exception) {
            handleServerError(response, "Unable to process booking request.", exception);
        }
    }

    /**
     * Routes manager-only booking edit requests.
     *
     * @param request the incoming request
     * @param response the JSON response
     * @throws ServletException if servlet processing fails
     * @throws IOException if writing the response fails
     */
    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        try {
            String token = requireManager(request, response);
            if (token == null) {
                return;
            }
            if (PATH_EDIT.equals(request.getPathInfo())) {
                handleEdit(request, response, token);
            } else if (PATH_RESCHEDULE.equals(request.getPathInfo())) {
                handleReschedule(request, response, token);
            } else {
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
            }
        } catch (RuntimeException exception) {
            handleServerError(response, "Unable to process booking request.", exception);
        }
    }

    /**
     * Responds to CORS preflight requests for the booking API.
     *
     * @param request the incoming preflight request
     * @param response the response receiving CORS headers
     */
    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");
        response.setStatus(HttpServletResponse.SC_OK);
    }

    // Authorization helpers

    /**
     * Authorizes staff roles that can view the operational booking ledger.
     *
     * @param request the request containing an access token
     * @param response the response used for authorization errors
     * @return the validated token, or {@code null} when unauthorized
     * @throws IOException if writing an authorization response fails
     */
    private String requireOps(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return AuthUtils.requireRole(request, response, sessionDao, "manager", "staff", "attendant");
    }

    /**
     * Authorizes staff who may check vehicles in, out, or relocate them.
     *
     * @param request the request containing an access token
     * @param response the response used for authorization errors
     * @return the validated token, or {@code null} when unauthorized
     * @throws IOException if writing an authorization response fails
     */
    private String requireManualOps(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return AuthUtils.requireRole(request, response, sessionDao, "manager", "staff");
    }

    /**
     * Authorizes booking-management actions restricted to managers.
     *
     * @param request the request containing an access token
     * @param response the response used for authorization errors
     * @return the validated token, or {@code null} when unauthorized
     * @throws IOException if writing an authorization response fails
     */
    private String requireManager(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return AuthUtils.requireRole(request, response, sessionDao, "manager");
    }

    /**
     * Authorizes actions restricted to administrators.
     */
    private String requireAdmin(HttpServletRequest request, HttpServletResponse response) throws IOException {
        return AuthUtils.requireRole(request, response, sessionDao, "manager");
    }

    // Endpoint handlers

    /**
     * Returns the staff ledger, limiting attendant users to operational fields.
     *
     * @param response the JSON response
     * @param token the authorized staff token
     * @throws IOException if writing the response fails
     */
    private void handleList(HttpServletResponse response, String token) throws IOException {
        try {
            List<Booking> bookings = bookingDao.findBookingsForLedger();
            boolean attendant = "attendant".equalsIgnoreCase(sessionDao.getRoleByToken(token));
            StringBuilder json = new StringBuilder("[");
            for (int index = 0; index < bookings.size(); index++) {
                if (attendant) {
                    appendAttendantBookingJson(json, bookings.get(index));
                } else {
                    appendFullBookingJson(json, bookings.get(index));
                }
                if (index + 1 < bookings.size()) {
                    json.append(',');
                }
            }
            json.append(']');
            response.getWriter().write(json.toString());
        } catch (Exception exception) {
            log("Unable to load the booking ledger", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to load bookings.");
        }
    }

    /**
     * Returns bookings matched by a customer's phone number, email, or plate.
     *
     * @param request the request containing the {@code query} parameter
     * @param response the JSON response
     * @throws IOException if writing the response fails
     */
    private void handleTrack(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String query = trim(request.getParameter("query"));
        if (query.isEmpty()) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Search query is required.");
            return;
        }
        try {
            List<Booking> bookings = bookingDao.findBookingsForTracking(query);
            StringBuilder json = new StringBuilder("{\"success\":true,\"bookings\":[");
            for (int index = 0; index < bookings.size(); index++) {
                appendTrackingBookingJson(json, bookings.get(index));
                if (index + 1 < bookings.size()) {
                    json.append(',');
                }
            }
            json.append("]}");
            response.getWriter().write(json.toString());
        } catch (Exception exception) {
            log("Unable to track bookings", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to track bookings.");
        }
    }

    /**
     * Returns bookings without OTP only when the lookup value is owned by the
     * currently authenticated customer account. All returned records are also
     * restricted to that account, preventing a forged browser request from
     * exposing another customer's bookings.
     */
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

    /** Sends an OTP to the email address attached to the matching booking records. */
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

    /** Verifies the email OTP before returning tracking data. */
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

    /**
     * Checks an active booking in.
     *
     * @param request the request containing {@code bookingId}
     * @param response the JSON response
     * @param token the authorized staff token
     * @throws IOException if writing the response fails
     */
    private void handleCheckIn(HttpServletRequest request, HttpServletResponse response, String token) throws IOException {
        Integer bookingId = parsePositiveId(request.getParameter("bookingId"));
        if (bookingId == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid booking ID.");
            return;
        }
        try {
            BookingOperationResult result = bookingDao.checkIn(bookingId);
            if (!result.isSuccess()) {
                writeOperationError(response, result);
                return;
            }
            recordAudit(token, "BOOKING_CHECK_IN", bookingId, result.getMessage());
            response.getWriter().write("{\"success\":true,\"message\":\"" + escapeJson(result.getMessage()) + "\"}");
        } catch (Exception exception) {
            handleServerError(response, "Unable to check in booking.", exception);
        }
    }

    /**
     * Checks an occupied booking out.
     *
     * @param request the request containing {@code bookingId}
     * @param response the JSON response
     * @param token the authorized staff token
     * @throws IOException if writing the response fails
     */
    private void handleCheckOut(HttpServletRequest request, HttpServletResponse response, String token) throws IOException {
        Integer bookingId = parsePositiveId(request.getParameter("bookingId"));
        if (bookingId == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid booking ID.");
            return;
        }
        try {
            BookingOperationResult result = bookingDao.checkOut(bookingId);
            if (!result.isSuccess()) {
                writeOperationError(response, result);
                return;
            }
            recordAudit(token, "BOOKING_CHECK_OUT", bookingId, result.getMessage());
            response.getWriter().write("{\"success\":true,\"nextBookingExists\":false,\"overstayMinutes\":0,"
                    + "\"penaltyAmount\":0,\"earlyCheckout\":false,\"message\":\""
                    + escapeJson(result.getMessage()) + "\"}");
        } catch (Exception exception) {
            handleServerError(response, "Unable to check out booking.", exception);
        }
    }

    /**
     * Moves an occupied vehicle to an empty slot.
     *
     * @param request the request containing booking, slot, and reason parameters
     * @param response the JSON response
     * @param token the authorized staff token
     * @throws IOException if writing the response fails
     */
    private void handleRelocate(HttpServletRequest request, HttpServletResponse response, String token) throws IOException {
        Integer bookingId = parsePositiveId(request.getParameter("bookingId"));
        Integer slotId = parsePositiveId(request.getParameter("newSlotId"));
        String reason = trim(request.getParameter("reason"));
        if (bookingId == null || slotId == null || reason.isEmpty()) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Booking ID, destination slot, and reason are required.");
            return;
        }
        try {
            BookingOperationResult result = bookingDao.relocate(bookingId, slotId, reason);
            if (!result.isSuccess()) {
                writeOperationError(response, result);
                return;
            }
            Booking booking = bookingDao.findBookingDetails(bookingId);
            String oldSlotCode = (String) result.getPreviousValue();
            recordAudit(token, "CHECKED_IN_SLOT_RELOCATE", bookingId, reason);
            response.getWriter().write("{\"success\":true,\"oldSlotCode\":\"" + escapeJson(oldSlotCode)
                    + "\",\"newSlotCode\":\"" + escapeJson(slotCode(booking == null ? null : booking.getSlotId()))
                    + "\",\"message\":\"Vehicle relocated successfully.\"}");
        } catch (Exception exception) {
            handleServerError(response, "Unable to relocate vehicle.", exception);
        }
    }

    /**
     * Reschedules an existing booking to a new time slot.
     * Cancels the old booking and creates a new linked booking atomically.
     */
    private void handleReschedule(HttpServletRequest request, HttpServletResponse response, String token) throws IOException {
        Integer bookingId = parsePositiveId(request.getParameter("bookingId"));
        Integer slotId = parsePositiveId(request.getParameter("newSlotId"));
        if (bookingId == null || slotId == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Booking ID, new slot, target time, departure time, and reason are required.");
            return;
        }
        String reason = trim(request.getParameter("reason"));
        Date newTargetTime = parseDate(request.getParameter("newTargetTime"));
        Date newDepartureTime = parseDate(request.getParameter("newDepartureTime"));
        if (newTargetTime == null || newDepartureTime == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Valid target time and departure time (yyyy-MM-dd'T'HH:mm:ss) are required.");
            return;
        }
        if (!newDepartureTime.after(newTargetTime)) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Departure time must be after target time.");
            return;
        }
        try {
            BookingOperationResult result = bookingDao.rescheduleBooking(
                    bookingId, slotId, newTargetTime, newDepartureTime, reason);
            if (!result.isSuccess()) {
                writeOperationError(response, result);
                return;
            }
            Booking neu = (Booking) result.getBooking();
            recordAudit(token, "BOOKING_RESCHEDULE", bookingId,
                    "Rescheduled to booking " + (neu != null ? neu.getBookingId() : "?"));
            response.getWriter().write("{\"success\":true,"
                    + "\"oldBookingId\":" + bookingId + ","
                    + "\"newBookingId\":" + (neu != null ? neu.getBookingId() : -1) + ","
                    + "\"message\":\"" + escapeJson(result.getMessage()) + "\"}");
        } catch (Exception exception) {
            handleServerError(response, "Unable to reschedule booking.", exception);
        }
    }

    /**
     * Approves a pending booking and reserves its slot.
     *
     * @param request the request containing {@code bookingId}
     * @param response the JSON response
     * @param token the authorized manager token
     * @throws IOException if writing the response fails
     */
    private void handleApprove(HttpServletRequest request, HttpServletResponse response, String token) throws IOException {
        Integer bookingId = parsePositiveId(request.getParameter("bookingId"));
        if (bookingId == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid booking ID.");
            return;
        }
        try {
            BookingOperationResult result = bookingDao.approve(bookingId);
            if (!result.isSuccess()) {
                writeOperationError(response, result);
                return;
            }
            recordAudit(token, "BOOKING_APPROVE", bookingId, result.getMessage());
            response.getWriter().write("{\"success\":true,\"message\":\"" + escapeJson(result.getMessage()) + "\"}");
        } catch (Exception exception) {
            handleServerError(response, "Unable to approve booking.", exception);
        }
    }

    /**
     * Approves a corrected license plate for an active booking.
     *
     * @param request the request containing vehicle change parameters
     * @param response the JSON response
     * @param token the authorized manager token
     * @throws IOException if writing the response fails
     */
    private void handleApproveVehicleChange(HttpServletRequest request, HttpServletResponse response, String token)
            throws IOException {
        Integer bookingId = parsePositiveId(request.getParameter("bookingId"));
        String licensePlate = trim(request.getParameter("newLicensePlate")).toUpperCase(Locale.ROOT);
        String reason = trim(request.getParameter("reason"));
        if (bookingId == null || reason.isEmpty() || !InputValidator.isValidLicensePlate(licensePlate)) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "A valid booking ID, license plate, and approval reason are required.");
            return;
        }
        try {
            Booking before = bookingDao.findBookingDetails(bookingId);
            BookingOperationResult result = bookingDao.changeLicensePlate(bookingId, licensePlate, reason);
            if (!result.isSuccess()) {
                writeOperationError(response, result);
                return;
            }
            recordAudit(token, "BOOKING_VEHICLE_CHANGE_APPROVED", bookingId, reason);
            response.getWriter().write("{\"success\":true,\"bookingId\":" + bookingId
                    + ",\"oldLicensePlate\":\"" + escapeJson(before == null ? "" : before.getLicensePlate())
                    + "\",\"newLicensePlate\":\"" + escapeJson(licensePlate) + "\"}");
        } catch (Exception exception) {
            handleServerError(response, "Unable to approve vehicle change.", exception);
        }
    }

    /**
     * Approves a corrected vehicle type for an active booking.
     *
     * @param request the request containing vehicle type change parameters
     * @param response the JSON response
     * @param token the authorized manager token
     * @throws IOException if writing the response fails
     */
    private void handleApproveVehicleTypeChange(HttpServletRequest request, HttpServletResponse response,
            String token) throws IOException {
        Integer bookingId = parsePositiveId(request.getParameter("bookingId"));
        String vehicleType = trim(request.getParameter("newVehicleType"));
        String reason = trim(request.getParameter("reason"));
        if (bookingId == null || vehicleType.isEmpty() || reason.isEmpty()
                || !InputValidator.isValidLoginInput(vehicleType, 50)
                || !InputValidator.isValidLoginInput(reason, 500)) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "A valid booking ID, vehicle type, and approval reason are required.");
            return;
        }
        try {
            Booking before = bookingDao.findBookingDetails(bookingId);
            BookingOperationResult result = bookingDao.changeVehicleType(bookingId, vehicleType, reason);
            if (!result.isSuccess()) {
                writeOperationError(response, result);
                return;
            }
            Booking updated = bookingDao.findBookingDetails(bookingId);
            recordAudit(token, "BOOKING_VEHICLE_TYPE_CHANGE_APPROVED", bookingId, reason);
            response.getWriter().write("{\"success\":true,\"bookingId\":" + bookingId
                    + ",\"oldVehicleType\":\"" + escapeJson(vehicleTypeName(before))
                    + "\",\"newVehicleType\":\"" + escapeJson(vehicleTypeName(updated)) + "\"}");
        } catch (Exception exception) {
            handleServerError(response, "Unable to approve vehicle type change.", exception);
        }
    }

    /**
     * Cancels a non-checked-in booking and releases its reserved slot.
     *
     * @param request the request containing cancellation parameters
     * @param response the JSON response
     * @param token the authorized manager token
     * @throws IOException if writing the response fails
     */
    private void handleCancel(HttpServletRequest request, HttpServletResponse response, String token) throws IOException {
        Integer bookingId = parsePositiveId(request.getParameter("bookingId"));
        String reason = trim(request.getParameter("reason"));
        if (bookingId == null || reason.isEmpty()) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Booking ID and cancellation reason are required.");
            return;
        }
        try {
            BookingOperationResult result = bookingDao.cancel(bookingId, reason);
            if (!result.isSuccess()) {
                writeOperationError(response, result);
                return;
            }
            recordAudit(token, "BOOKING_CANCEL", bookingId, reason);
            response.getWriter().write("{\"success\":true,\"refundRequired\":false,\"message\":\""
                    + escapeJson(result.getMessage()) + "\"}");
        } catch (Exception exception) {
            handleServerError(response, "Unable to cancel booking.", exception);
        }
    }

    /**
     * Removes an inactive booking when its related database records allow it.
     *
     * @param request the request containing {@code bookingId}
     * @param response the JSON response
     * @param token the authorized manager token
     * @throws IOException if writing the response fails
     */
    private void handleRemove(HttpServletRequest request, HttpServletResponse response, String token) throws IOException {
        Integer bookingId = parsePositiveId(request.getParameter("bookingId"));
        if (bookingId == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid booking ID.");
            return;
        }
        try {
            BookingOperationResult result = bookingDao.removeCompletedBooking(bookingId);
            if (!result.isSuccess()) {
                writeOperationError(response, result);
                return;
            }
            recordAudit(token, "BOOKING_REMOVE", bookingId, result.getMessage());
            response.getWriter().write("{\"success\":true,\"message\":\"" + escapeJson(result.getMessage()) + "\"}");
        } catch (Exception exception) {
            handleServerError(response, "This booking cannot be removed safely.", exception);
        }
    }

    /**
     * Edits an existing booking after validating identifiers, date range, and plate format.
     *
     * @param request the request containing booking edit parameters
     * @param response the JSON response
     * @param token the authorized manager token
     * @throws IOException if writing the response fails
     */
    private void handleEdit(HttpServletRequest request, HttpServletResponse response, String token) throws IOException {
        Integer bookingId = parsePositiveId(request.getParameter("bookingId"));
        Integer vehicleTypeId = parsePositiveId(request.getParameter("vehicleType"));
        Integer slotId = parsePositiveId(request.getParameter("slotId"));
        String customerName = trim(request.getParameter("customerName"));
        String customerPhone = trim(request.getParameter("customerPhone"));
        String customerEmail = normalizeEmail(request.getParameter("customerEmail"));
        String licensePlate = trim(request.getParameter("licensePlate")).toUpperCase(Locale.ROOT);
        String reason = trim(request.getParameter("reason"));
        Date targetTime = parseDate(request.getParameter("targetTime"));
        Date departureTime = parseDate(request.getParameter("departureTime"));
        Booking current = bookingId == null ? null : bookingDao.findBookingDetails(bookingId);
        if (current == null) {
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "Booking was not found.");
            return;
        }
        if (customerName.isEmpty()) {
            customerName = trim(current.getCustomerName());
        }
        if (customerPhone.isEmpty()) {
            customerPhone = trim(current.getCustomerPhone());
        }
        if (customerEmail.isEmpty()) {
            customerEmail = normalizeEmail(current.getCustomerEmail());
        }
        if (bookingId == null || vehicleTypeId == null || slotId == null || reason.isEmpty()
                || targetTime == null || departureTime == null || !departureTime.after(targetTime)
                || !InputValidator.isValidLicensePlate(licensePlate, vehicleTypeId)) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid or missing booking edit parameters.");
            return;
        }
        if (!InputValidator.isValidVietnameseName(customerName)) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Customer name contains invalid characters.");
            return;
        }
        if (!customerPhone.matches("^[0-9]{10}$")) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Customer phone must be exactly 10 digits.");
            return;
        }
        if (!isValidEmail(customerEmail)) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Customer email is invalid.");
            return;
        }
        try {
            BookingOperationResult result = bookingDao.updateBooking(bookingId, customerName, customerPhone,
                    customerEmail, licensePlate, vehicleTypeId, slotId, targetTime, departureTime, reason);
            if (!result.isSuccess()) {
                writeOperationError(response, result);
                return;
            }
            Booking updated = bookingDao.findBookingDetails(bookingId);
            recordAudit(token, "BOOKING_EDIT", bookingId, reason);
            StringBuilder json = new StringBuilder("{\"success\":true,\"message\":\"Booking updated successfully.\",\"booking\":");
            appendFullBookingJson(json, updated);
            json.append('}');
            response.getWriter().write(json.toString());
        } catch (Exception exception) {
            handleServerError(response, "Unable to update booking.", exception);
        }
    }

    // JSON helpers

    /**
     * Appends the complete booking representation used by managers and tracking.
     *
     * @param json the JSON buffer
     * @param booking the booking to serialize
     */
    private void appendFullBookingJson(StringBuilder json, Booking booking) {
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

    /** Appends customer tracking data, including any recorded cancellation refund. */
    private void appendTrackingBookingJson(StringBuilder json, Booking booking) {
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

    /**
     * Appends the reduced operational booking representation visible to attendants.
     *
     * @param json the JSON buffer
     * @param booking the booking to serialize
     */
    private void appendAttendantBookingJson(StringBuilder json, Booking booking) {
        json.append('{');
        appendJsonNumber(json, "bookingId", booking.getBookingId()).append(',');
        appendJsonString(json, "vehiclePlate", booking.getLicensePlate()).append(',');
        appendJsonString(json, "bookingStatus", booking.getStatus()).append(',');
        appendJsonString(json, "checkInState", checkInState(booking.getStatus())).append(',');
        appendJsonString(json, "checkOutState", checkOutState(booking.getStatus())).append(',');
        appendJsonString(json, "bookingType", resolveBookingType(booking));
        json.append('}');
    }

    /**
     * Categorizes the reservation into an industry-standard booking typology
     * to facilitate staff dashboard filtering and UI badge rendering.
     */
    private String resolveBookingType(Booking booking) {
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

    /**
     * Appends a JSON string property.
     *
     * @param json the JSON buffer
     * @param name the property name
     * @param value the property value
     * @return the supplied buffer
     */
    private StringBuilder appendJsonString(StringBuilder json, String name, String value) {
        return json.append('"').append(name).append("\":\"").append(escapeJson(value)).append('"');
    }

    /**
     * Appends a JSON numeric property or {@code null}.
     *
     * @param json the JSON buffer
     * @param name the property name
     * @param value the numeric value
     * @return the supplied buffer
     */
    private StringBuilder appendJsonNumber(StringBuilder json, String name, Number value) {
        return json.append('"').append(name).append("\":").append(value == null ? "null" : value);
    }

    // Response and validation helpers

    /**
     * Configures a response for a UTF-8 JSON API result.
     *
     * @param response the response to configure
     */
    private void prepareJson(HttpServletResponse response) {
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Access-Control-Allow-Origin", "*");
    }

    /**
     * Writes a standard JSON error response.
     *
     * @param response the response to write
     * @param status the HTTP status code
     * @param message a user-safe error message
     * @throws IOException if writing the response fails
     */
    private void writeError(HttpServletResponse response, int status, String message) throws IOException {
        prepareJson(response);
        response.setStatus(status);
        response.getWriter().write("{\"success\":false,\"message\":\"" + escapeJson(message) + "\"}");
    }

    /**
     * Converts a DAO operation failure into its appropriate HTTP response.
     *
     * @param response the response to write
     * @param result the failed DAO operation
     * @throws IOException if writing the response fails
     */
    private void writeOperationError(HttpServletResponse response, BookingOperationResult result) throws IOException {
        int status = "SLOT_UNAVAILABLE".equals(result.getCode()) || "SLOT_CONFLICT".equals(result.getCode())
                ? HttpServletResponse.SC_CONFLICT : HttpServletResponse.SC_BAD_REQUEST;
        writeError(response, status, result.getMessage());
    }

    /**
     * Logs an unexpected exception and sends a safe server-error response.
     *
     * @param response the response to write
     * @param message a user-safe error message
     * @param exception the exception to log
     * @throws IOException if writing the response fails
     */
    private void handleServerError(HttpServletResponse response, String message, Exception exception) throws IOException {
        log(message, exception);
        writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, message);
    }

    /**
     * Persists an audit event without changing the outcome of a successful booking operation.
     *
     * @param token the authorized staff token
     * @param action the audit action code
     * @param bookingId the affected booking identifier
     * @param detail optional operation detail
     */
    private void recordAudit(String token, String action, Integer bookingId, String detail) {
        try {
            String staffId = sessionDao.getStaffIdByToken(token);
            auditLogDao.record(staffId == null ? null : Integer.valueOf(staffId), action, "Booking",
                    String.valueOf(bookingId), detail);
        } catch (Exception exception) {
            log("Booking operation succeeded but audit logging failed", exception);
        }
    }

    /**
     * Parses a positive integer identifier.
     *
     * @param value the raw request value
     * @return the positive identifier, or {@code null} if invalid
     */
    private Integer parsePositiveId(String value) {
        try {
            int parsed = Integer.parseInt(trim(value));
            return parsed > 0 ? Integer.valueOf(parsed) : null;
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    /**
     * Parses the API local date-time format into a {@link Date}.
     *
     * @param value the raw ISO-like date-time text
     * @return the parsed date, or {@code null} when invalid
     */
    private Date parseDate(String value) {
        try {
            return new SimpleDateFormat(DATE_PATTERN).parse(trim(value));
        } catch (Exception exception) {
            return null;
        }
    }

    /**
     * Formats a date for the JSON API.
     *
     * @param value the date to format
     * @return the formatted date text, or an empty string for {@code null}
     */
    private String formatDate(Date value) {
        return value == null ? "" : new SimpleDateFormat(DATE_PATTERN).format(value);
    }

    /**
     * Returns a trimmed string, using an empty string for {@code null}.
     *
     * @param value the source value
     * @return the trimmed value
     */
    private String trim(String value) {
        return value == null ? "" : value.trim();
    }

    /** Returns the first matching booking that can receive OTP email. */
    private Booking firstBookingWithEmail(List<Booking> bookings) {
        if (bookings == null) {
            return null;
        }
        for (Booking booking : bookings) {
            if (booking != null && isValidEmail(normalizeEmail(booking.getCustomerEmail()))) {
                return booking;
            }
        }
        return null;
    }

    /** Produces a namespaced OTP key so tracking codes do not collide with password reset codes. */
    private String trackOtpKey(String email) {
        return "booking-track:" + normalizeEmail(email);
    }

    private String generateOtp() {
        return String.valueOf(100000 + OTP_RANDOM.nextInt(900000));
    }

    private String normalizeEmail(String email) {
        return trim(email).toLowerCase(Locale.ROOT);
    }

    private String normalizePhone(String phone) {
        return trim(phone).replaceAll("[^0-9]", "");
    }

    private String normalizePlate(String plate) {
        return trim(plate).replaceAll("[^A-Za-z0-9]", "").toUpperCase(Locale.ROOT);
    }

    private boolean isAccountContact(String query, Customer customer) {
        boolean emailMatch = !normalizeEmail(query).isEmpty()
                && normalizeEmail(query).equals(normalizeEmail(customer.getEmail()));
        String queryPhone = normalizePhone(query);
        boolean phoneMatch = !queryPhone.isEmpty() && queryPhone.equals(normalizePhone(customer.getPhone()));
        return emailMatch || phoneMatch;
    }

    private boolean hasBookingPlate(List<Booking> bookings, String plate) {
        for (Booking booking : bookings) {
            if (plate.equals(normalizePlate(booking.getLicensePlate()))) {
                return true;
            }
        }
        return false;
    }

    private boolean hasRegisteredPlate(Integer customerId, String plate) {
        for (Vehicle vehicle : vehicleDao.findByCustomerId(customerId)) {
            if (plate.equals(normalizePlate(vehicle.getLicensePlate()))) {
                return true;
            }
        }
        return false;
    }

    private boolean hasMonthlyPassPlate(Integer customerId, String plate) {
        for (MonthlyPass monthlyPass : monthlyPassDao.findByCustomerId(customerId)) {
            if (plate.equals(normalizePlate(monthlyPass.getLicensePlate()))) {
                return true;
            }
        }
        return false;
    }

    private void writeTrackingBookings(HttpServletResponse response, List<Booking> bookings,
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

    private Integer resolveCustomerId(HttpServletRequest request) {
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

    private boolean isValidEmail(String email) {
        return email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    }

    private String maskEmail(String email) {
        String normalized = normalizeEmail(email);
        int at = normalized.indexOf('@');
        if (at <= 0) {
            return "";
        }
        String local = normalized.substring(0, at);
        String domain = normalized.substring(at + 1);
        String maskedLocal = local.length() <= 2
                ? local.substring(0, 1) + "***"
                : local.substring(0, 2) + "***" + local.substring(local.length() - 1);
        return maskedLocal + "@" + domain;
    }

    /**
     * Escapes a string for inclusion in manually constructed JSON.
     *
     * @param value the unescaped value
     * @return the escaped value
     */
    private String escapeJson(String value) {
        return trim(value).replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "\\r");
    }

    /**
     * Extracts a slot code without exposing a nullable relation to callers.
     *
     * @param slot the parking slot
     * @return the slot code or an empty string
     */
    private String slotCode(Parkingslot slot) {
        return slot == null ? "" : slot.getSlotCode();
    }

    /**
     * Extracts a parking-area code from a slot.
     *
     * @param slot the parking slot
     * @return the area code or an empty string
     */
    private String areaCode(Parkingslot slot) {
        return slot == null || slot.getAreaId() == null ? "" : slot.getAreaId().getAreaCode();
    }

    /**
     * Extracts the display vehicle-type name from a booking.
     *
     * @param booking the booking
     * @return the type name or an empty string
     */
    private String vehicleTypeName(Booking booking) {
        Vehicletype type = booking == null ? null : booking.getVehicleTypeId();
        return type == null ? "" : type.getTypeName();
    }

    /**
     * Calculates the attendant-facing check-in state.
     *
     * @param status the booking status
     * @return the check-in state
     */
    private String checkInState(String status) {
        String normalized = trim(status).toLowerCase(Locale.ROOT);
        if ("occupied".equals(normalized) || "completed".equals(normalized)) {
            return "checked_in";
        }
        return "cancelled".equals(normalized) || "canceled".equals(normalized) ? "canceled" : "pending";
    }

    /**
     * Calculates the attendant-facing check-out state.
     *
     * @param status the booking status
     * @return the check-out state
     */
    private String checkOutState(String status) {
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
     * Public customer self-cancellation endpoint.
     * Validates customer details and processes cancellation and refund.
     */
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

            String bookingStatus = trim(booking.getStatus()).toLowerCase(Locale.ROOT);
            boolean cancellable = "active".equals(bookingStatus) || "confirmed".equals(bookingStatus)
                    || "pending-approval".equals(bookingStatus) || "needs-review".equals(bookingStatus);
            if (!cancellable) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Booking is not active and cannot be cancelled.");
                return;
            }

            // Use the same identifiers and normalization rules as customer tracking.
            boolean emailMatch = booking.getCustomerEmail() != null
                    && trim(booking.getCustomerEmail()).equalsIgnoreCase(verification);
            String verificationDigits = verification.replaceAll("[^0-9]", "");
            String bookingPhoneDigits = trim(booking.getCustomerPhone()).replaceAll("[^0-9]", "");
            boolean phoneMatch = !verificationDigits.isEmpty() && verificationDigits.equals(bookingPhoneDigits);
            String verificationPlate = verification.replaceAll("[^A-Za-z0-9]", "").toUpperCase(Locale.ROOT);
            String bookingPlate = trim(booking.getLicensePlate()).replaceAll("[^A-Za-z0-9]", "").toUpperCase(Locale.ROOT);
            boolean plateMatch = !verificationPlate.isEmpty() && verificationPlate.equals(bookingPlate);
            if (!emailMatch && !phoneMatch && !plateMatch) {
                writeError(response, HttpServletResponse.SC_FORBIDDEN,
                        "Provided email, phone number, or license plate does not match the booking record.");
                return;
            }

            // Check if targetTime has already passed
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

            // Use exact milliseconds so 23h59m receives 75%, while exactly 24h receives 100%.
            long diffMs = targetTime.getTime() - now.getTime();
            double refundPct = diffMs >= 24L * 60L * 60L * 1000L ? 1.0 : 0.75;

            // Trigger the cancellation in JpaController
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
