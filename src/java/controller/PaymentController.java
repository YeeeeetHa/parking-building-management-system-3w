package controller;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.persistence.EntityManager;

import dao.BookingJpaController;
import dao.BlacklistJpaController;
import dao.CustomerJpaController;
import dao.MonthlyPassJpaController;
import dao.ParkingslotJpaController;
import dao.PricingrulesJpaController;
import dao.SlotholdJpaController;
import dao.SlotholdJpaController.SlotHoldResult;
import dao.TicketJpaController;
import dao.TicketJpaController.TicketView;
import dto.Booking;
import dto.Customer;
import dto.MonthlyPass;
import dto.Parkingslot;
import dto.Vehicletype;

import utils.InputValidator;
import utils.CustomerSessionManager;
import utils.JpaFactory;
import utils.VNPayService;

/**
 * Handles customer booking payment, slot hold, quote, and ticket lookup APIs.
 *
 * <p>Endpoints are under /api/v1/payment/*.</p>
 */
@WebServlet(name = "PaymentController", urlPatterns = { "/api/v1/payment/*" })
public class PaymentController extends HttpServlet {

    private final BookingJpaController bookingDao = JpaFactory.getBookingController();
    private final BlacklistJpaController blacklistDao = JpaFactory.getBlacklistController();
    private final CustomerJpaController customerDao = JpaFactory.getCustomerController();
    private final MonthlyPassJpaController monthlyPassDao = JpaFactory.getMonthlyPassController();
    private final TicketJpaController ticketDao = JpaFactory.getTicketController();
    private final PricingrulesJpaController pricingDao = JpaFactory.getPricingrulesController();
    private final ParkingslotJpaController slotDao = JpaFactory.getParkingslotController();
    private final SlotholdJpaController holdDao = JpaFactory.getSlotholdController();
    private final CustomerSessionManager customerSessions = CustomerSessionManager.getInstance();

    private static final int SLOT_HOLD_MINUTES = 10;

    /**
     * Reads the minimum booking lead time (in minutes) from SystemConfig.
     * Combines BOOKING_LEAD_MINUTES (backend enforcement) and
     * BOOKING_UI_BUFFER_MINUTES (customer completion buffer).
     *
     * @return combined lead minutes, defaulting to 15 if config is unavailable
     */
    private int getBookingLeadMinutes() {
        try {
            int lead = Integer.parseInt(
                JpaFactory.getSystemConfigController().getValue("BOOKING_LEAD_MINUTES"));
            int buffer = Integer.parseInt(
                JpaFactory.getSystemConfigController().getValue("BOOKING_UI_BUFFER_MINUTES"));
            return Math.max(1, lead + buffer);
        } catch (Exception e) {
            return 15; // sensible fallback
        }
    }
    private static final boolean USE_MOCK_VNPAY = true;

    /**
     * Checks SystemConfig table to determine if real VNPay Sandbox is enabled vs simulated Mock VNPay.
     *
     * @return true if VNPAY_REAL_SANDBOX_ENABLED is 'TRUE', false otherwise
     */
    private boolean isRealVnpayEnabled() {
        return true; // Forced to true for VNPay sandbox integration
    }

    /**
     * Handles CORS preflight.
     *
     * @param request HTTP request
     * @param response HTTP response
     */
    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");
        response.setStatus(HttpServletResponse.SC_OK);
    }

    /**
     * Dispatches POST endpoints.
     *
     * @param request HTTP request
     * @param response HTTP response
     * @throws ServletException on servlet error
     * @throws IOException on I/O error
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        prepareJson(response);

        String pathInfo = request.getPathInfo();
        if (isRateLimitedPaymentAction(pathInfo, request)) {
            response.setStatus(429);
            response.getWriter().write("{\"success\":false,\"error\":\"RATE_LIMIT_EXCEEDED\",\"message\":\"Too many payment attempts. Please wait a moment and try again.\"}");
            return;
        }

        if ("/create".equals(pathInfo)) handleCreate(request, response);
        else if ("/hold".equals(pathInfo)) handleAcquireHold(request, response);
        else if ("/hold/release".equals(pathInfo)) handleReleaseHold(request, response);
        else if ("/hold/renew".equals(pathInfo)) handleRenewHold(request, response);
        else if ("/confirm".equals(pathInfo)) handleConfirm(request, response);
        else if ("/cancel".equals(pathInfo)) handleCancelPayment(request, response);
        else response.setStatus(HttpServletResponse.SC_NOT_FOUND);
    }

    /**
     * Dispatches GET endpoints.
     *
     * @param request HTTP request
     * @param response HTTP response
     * @throws ServletException on servlet error
     * @throws IOException on I/O error
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String pathInfo = request.getPathInfo();
        if ("/return".equals(pathInfo)) handleReturn(request, response);
        else {
            prepareJson(response);

            if ("/slots".equals(pathInfo)) handleGetSlots(request, response);
            else if ("/slots/auto-pick".equals(pathInfo)) handleAutoPick(request, response);
            else if ("/validate-slot".equals(pathInfo)) handleValidateSlot(request, response);
            else if ("/quote".equals(pathInfo)) handleQuote(request, response);
            else if ("/monthly-pass-eligibility".equals(pathInfo)) handleMonthlyPassEligibility(request, response);
            else if ("/vehicle-conflict".equals(pathInfo)) handleVehicleConflict(request, response);
            else if ("/ticket".equals(pathInfo)) handleGetTicket(request, response);
            else if ("/captcha".equals(pathInfo)) handleCaptcha(request, response);
            else response.setStatus(HttpServletResponse.SC_NOT_FOUND);
        }
    }

    private boolean isRateLimitedPaymentAction(String pathInfo, HttpServletRequest request) {
        if (!"/create".equals(pathInfo)
                && !"/confirm".equals(pathInfo)
                && !"/cancel".equals(pathInfo)) {
            return false;
        }
        return utils.RateLimiter.getInstance().isRateLimited(
                getClientIp(request),
                request.getParameter("customerEmail"),
                request.getParameter("customerPhone"));
    }

    /**
     * Creates a booking and either starts VNPay or creates a cash ticket.
     *
     * @param request HTTP request
     * @param response HTTP response
     * @throws IOException on I/O error
     * @throws ServletException on servlet error
     */
    private void handleCreate(HttpServletRequest request, HttpServletResponse response)
            throws IOException, ServletException {
        String customerName = trim(request.getParameter("customerName"));
        String customerPhone = trim(request.getParameter("customerPhone"));
        String customerEmail = trim(request.getParameter("customerEmail"));
        String licensePlate = trim(request.getParameter("licensePlate"));
        Integer vehicleType = parseInteger(request.getParameter("vehicleType"));
        Integer slotId = parseInteger(request.getParameter("slotId"));
        Integer holdId = parseInteger(request.getParameter("holdId"));
        String holdToken = trim(request.getParameter("holdToken"));
        String paymentMethod = defaultValue(request.getParameter("paymentMethod"), "Cash");
        boolean monthlyPassRequested = Boolean.parseBoolean(
                defaultValue(request.getParameter("monthlyPassRequested"), "false"));

        // Verify CAPTCHA first if enabled
        boolean captchaEnabled = true;
        try {
            String val = JpaFactory.getSystemConfigController().getValue("CAPTCHA_ENABLED");
            if (val != null) {
                captchaEnabled = Boolean.parseBoolean(val.trim());
            }
        } catch (Exception e) {
            // fallback
        }
        if (captchaEnabled) {
            String captchaToken = trim(request.getParameter("captchaToken"));
            String captchaAnswer = trim(request.getParameter("captchaAnswer"));
            if (blank(captchaToken) || blank(captchaAnswer) 
                    || !utils.CaptchaStore.getInstance().verifyCaptcha(captchaToken, captchaAnswer)) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Incorrect or expired security code (CAPTCHA).");
                return;
            }
        }

        if (blank(customerName) || blank(customerEmail) || blank(licensePlate)
                || vehicleType == null || slotId == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Missing fields.");
            return;
        }
        if (!InputValidator.isValidVietnameseName(customerName)) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Full Name must contain only letters and spaces.");
            return;
        }
        if ((!blank(customerPhone) && !customerPhone.matches("^[0-9]{10}$"))
                || !customerEmail.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Phone number must be exactly 10 digits and email must be valid.");
            return;
        }
        if (!InputValidator.isValidLicensePlate(licensePlate, vehicleType)) {
            String example = vehicleType.intValue() == 1
                    ? "59-C1 12345 or 59-AA 12345"
                    : "59A-12345";
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "License plate does not match the selected vehicle type. Use Vietnamese format, e.g. " + example + ".");
            return;
        }

        if (!service.VehicleService.getInstance().isPlateApproved(licensePlate)) {
            writeError(response, HttpServletResponse.SC_FORBIDDEN, "This temporary license plate is awaiting Manager approval.");
            return;
        }

        Date targetTime;
        Date departureTime;
        try {
            targetTime = parseDate(request.getParameter("targetTime"));
            departureTime = parseDate(request.getParameter("departureTime"));
            int bookingLead = getBookingLeadMinutes();
            Date earliestArrival = new Date(System.currentTimeMillis() + bookingLead * 60_000L);
            if (targetTime.before(earliestArrival)) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                        "Please book at least " + bookingLead + " minutes before arrival.");
                return;
            }
            if (!departureTime.after(targetTime)) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Departure time must be after arrival time.");
                return;
            }
        } catch (Exception exception) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Arrival and departure time are required.");
            return;
        }

        // Resolve the authenticated customer (if any) up front so the booking can
        // be linked to the account even when the email/phone heuristic fails.
        Integer authenticatedCustomerId = resolveCustomerId(request);

        MonthlyPass coveringPass = null;
        if (monthlyPassRequested) {
            if (authenticatedCustomerId == null) {
                writeError(response, HttpServletResponse.SC_UNAUTHORIZED,
                        "Please log in again to use your monthly pass.");
                return;
            }
            coveringPass = findEligibleMonthlyPass(authenticatedCustomerId, licensePlate,
                    vehicleType, targetTime, departureTime);
            if (coveringPass == null) {
                response.setStatus(HttpServletResponse.SC_CONFLICT);
                response.getWriter().write("{\"success\":false,\"errorCode\":\"MONTHLY_PASS_NOT_ELIGIBLE\","
                        + "\"message\":\"The selected vehicle is no longer covered by an active monthly pass for this booking period.\"}");
                return;
            }
            Customer passCustomer = coveringPass.getCustomer();
            if (passCustomer == null
                    || !customerEmail.equalsIgnoreCase(trim(passCustomer.getEmail()))
                    || !samePhone(customerPhone, passCustomer.getPhone())) {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                response.getWriter().write("{\"success\":false,\"errorCode\":\"MONTHLY_PASS_ACCOUNT_MISMATCH\","
                        + "\"message\":\"Use the email and phone number registered to this monthly pass.\"}");
                return;
            }
        }

        boolean emailBlacklisted = blacklistDao.isEmailBlacklisted(customerEmail);
        boolean licensePlateBlacklisted = blacklistDao.isLicensePlateBlacklisted(licensePlate);
        boolean accountBlacklisted = blacklistDao.isCustomerAccountBlacklisted(
                authenticatedCustomerId, customerEmail);
        if (emailBlacklisted || licensePlateBlacklisted || accountBlacklisted) {
            String message = accountBlacklisted && !emailBlacklisted && !licensePlateBlacklisted
                    ? "This customer account contains a blacklisted email address or license plate"
                    : emailBlacklisted && licensePlateBlacklisted
                    ? "Mail and license plate are blacklisted"
                    : emailBlacklisted ? "Mail is blacklisted" : "License plate is blacklisted";
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.getWriter().write(
                    "{\"success\":false,\"errorCode\":\"BLACKLISTED_CUSTOMER\","
                    + "\"message\":\"" + message + "\"}");
            return;
        }

        try {
            bookingDao.expireAbandonedPayments(15);
            holdDao.expireSlotHolds();
            Booking booking = new Booking();
            booking.setCustomerName(customerName);
            booking.setCustomerPhone(blank(customerPhone) ? "" : customerPhone);
            booking.setCustomerEmail(customerEmail);
            Customer account = coveringPass != null
                    ? coveringPass.getCustomer()
                    : customerDao.findByEmail(customerEmail);
            // A valid customer token is authoritative: link to that account even
            // when the email/phone heuristic would otherwise fail.
            if (authenticatedCustomerId != null) {
                Customer authAccount = customerDao.findCustomer(authenticatedCustomerId);
                if (authAccount != null) {
                    account = authAccount;
                }
            }
            if (account != null && (authenticatedCustomerId != null
                    || samePhone(account.getPhone(), customerPhone))) {
                booking.setCustomer(account);
            }
            // source_type records where the booking was created, not the customer's
            // account/pass classification. CK_Booking_SourceType only permits
            // CUSTOMER, STAFF, and WALK_IN.
            booking.setSourceType("CUSTOMER");
            booking.setLicensePlate(licensePlate.toUpperCase());
            booking.setVehicleTypeId(new Vehicletype(vehicleType));
            booking.setSlotId(new Parkingslot(slotId));
            booking.setTargetTime(targetTime);
            booking.setDepartureTime(departureTime);
            // Store the canonical gateway name while allowing the request to force the real sandbox.
            booking.setPaymentMethod(coveringPass != null ? "Monthly Pass"
                    : isVNPay(paymentMethod) ? "VNPay" : paymentMethod);
            booking.setVnpayTxnRef(coveringPass == null && isVNPay(paymentMethod)
                    ? "TEMP-" + System.currentTimeMillis() : null);
            booking.setStatus("active");
            booking.setOverstayPenalty(BigDecimal.ZERO);
            booking.setCreatedAt(new Date());

            int bookingId = bookingDao.createAdvanceBooking(booking, holdId, holdToken);
            if (bookingId == -6) {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                response.getWriter().write("{\"success\":false,\"errorCode\":\"BLACKLISTED_CUSTOMER\","
                        + "\"message\":\"This email address or license plate is not allowed to make a booking. Please contact parking staff.\"}");
                return;
            }
            if (bookingId == -2) {
                response.setStatus(HttpServletResponse.SC_CONFLICT);
                response.getWriter().write("{\"success\":false,\"errorCode\":\"VEHICLE_TIME_CONFLICT\","
                        + "\"message\":\"This vehicle already has an active booking during that time.\"}");
                return;
            }
            if (bookingId == -3) {
                response.setStatus(HttpServletResponse.SC_CONFLICT);
                response.getWriter().write("{\"success\":false,\"errorCode\":\"ACTIVE_LIMIT_EXCEEDED\","
                        + "\"message\":\"You have reached the maximum active bookings limit (5). Please complete or cancel existing bookings.\"}");
                return;
            }
            if (bookingId == -5) {
                response.setStatus(HttpServletResponse.SC_CONFLICT);
                response.getWriter().write("{\"success\":false,\"errorCode\":\"RESTRICTED_BY_NO_SHOW\","
                        + "\"message\":\"Your account is temporarily restricted from making bookings due to multiple no-shows.\"}");
                return;
            }
            if (bookingId <= 0) {
                writeError(response, HttpServletResponse.SC_CONFLICT,
                        "That slot was just taken. Please pick another one.");
                return;
            }
            booking.setBookingId(bookingId);

            long amount = coveringPass != null ? 0L : calculateAmount(vehicleType, targetTime, departureTime);
            if (coveringPass != null) {
                TicketView ticket = ticketDao.createTicketForMonthlyPass(
                        bookingId, coveringPass.getPassId());
                if (ticket == null) {
                    writeError(response, HttpServletResponse.SC_CONFLICT, "Unable to create monthly-pass ticket.");
                    return;
                }
                sendConfirmationEmailAsync(bookingId, ticket, 0L);
                response.getWriter().write("{\"success\":true,\"bookingId\":" + bookingId
                        + ",\"ticketId\":" + ticket.getTicketId()
                        + ",\"qrText\":\"" + escapeJson(ticket.getQrText())
                        + "\",\"amount\":0,\"monthlyPass\":true,\"passCode\":\""
                        + escapeJson(coveringPass.getPassCode())
                        + "\",\"message\":\"Booking confirmed with monthly pass\"}");
                return;
            }
            if (isVNPay(paymentMethod)) {
                String txnRef = VNPayService.generateTxnRef(bookingId);
                bookingDao.updateTxnRef(bookingId, txnRef);
                boolean useMock = !"VNPay_Sandbox".equalsIgnoreCase(paymentMethod)
                        && !isRealVnpayEnabled();
                String paymentUrl = useMock
                        ? buildMockPaymentUrl(amount, txnRef, customerName)
                        : VNPayService.buildPaymentUrl(amount, txnRef, "SmartParking booking " + bookingId,
                                buildReturnUrl(request), getClientIp(request));
                response.getWriter().write("{\"success\":true,\"bookingId\":" + bookingId
                        + ",\"txnRef\":\"" + escapeJson(txnRef) + "\",\"amount\":" + amount
                        + ",\"paymentUrl\":\"" + escapeJson(paymentUrl) + "\"}");
                return;
            }

            TicketView ticket = ticketDao.createTicketForBooking(bookingId, paymentMethod, amount, false);
            if (ticket == null) {
                writeError(response, HttpServletResponse.SC_CONFLICT, "Unable to create ticket.");
                return;
            }
            sendConfirmationEmailAsync(bookingId, ticket, amount);
            response.getWriter().write("{\"success\":true,\"bookingId\":" + bookingId
                    + ",\"ticketId\":" + ticket.getTicketId()
                    + ",\"qrText\":\"" + escapeJson(ticket.getQrText())
                    + "\",\"message\":\"Booking confirmed successfully\"}");
        } catch (Exception exception) {
            java.util.logging.Logger.getLogger(PaymentController.class.getName())
                    .log(java.util.logging.Level.SEVERE, "Unable to create booking", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to create booking. Please try again.");
        }
    }

    private void handleCaptcha(HttpServletRequest request, HttpServletResponse response) throws IOException {
        boolean enabled = true;
        try {
            String val = JpaFactory.getSystemConfigController().getValue("CAPTCHA_ENABLED");
            if (val != null) {
                enabled = Boolean.parseBoolean(val.trim());
            }
        } catch (Exception e) {
            // fallback
        }
        if (!enabled) {
            response.getWriter().write("{\"success\":true,\"captchaEnabled\":false}");
            return;
        }
        utils.CaptchaStore.CaptchaInfo info = utils.CaptchaStore.getInstance().generateCaptcha();
        response.getWriter().write("{\"success\":true,\"captchaEnabled\":true,\"captchaToken\":\"" 
                + escapeJson(info.getToken()) + "\",\"question\":\"" + escapeJson(info.getQuestion()) + "\"}");
    }

    /**
     * Handles VNPAY return/callback.
     *
     * @param request HTTP request
     * @param response HTTP response
     * @throws IOException on I/O error
     * @throws ServletException on servlet error
     */
    private void handleReturn(HttpServletRequest request, HttpServletResponse response)
            throws IOException, ServletException {
        try {
            Map<String, String> params = new HashMap<String, String>();
            for (Map.Entry<String, String[]> entry : request.getParameterMap().entrySet()) {
                if (entry.getValue().length > 0) params.put(entry.getKey(), entry.getValue()[0]);
            }
            boolean hashValid = VNPayService.verifyReturnHash(params);
            String responseCode = params.get("vnp_ResponseCode");
            String txnRef = params.get("vnp_TxnRef");
            if (hashValid && "00".equals(responseCode) && "00".equals(params.get("vnp_TransactionStatus"))
                    && txnRef != null) {
                Booking booking = bookingDao.findByTxnRef(txnRef);
                if (booking != null && "active".equalsIgnoreCase(booking.getStatus())) {
                    long amount = calculateAmount(booking);
                    long returnedAmount = parseLong(params.get("vnp_Amount"), -1L);
                    if (returnedAmount != Math.multiplyExact(amount, 100L)) {
                        response.sendRedirect(getFrontendUrl() + "/customer/book?result=failed");
                        return;
                    }
                    TicketView ticket = ticketDao.createTicketForBooking(
                            booking.getBookingId(), booking.getPaymentMethod(), amount, true);
                    sendConfirmationEmailAsync(booking.getBookingId(), ticket, amount);
                    response.sendRedirect(getFrontendUrl() + "/customer/booking-qr?ticketId="
                            + urlEncode(String.valueOf(ticket.getTicketId())));
                    return;
                }
            }
            if (hashValid && txnRef != null) {
                Booking booking = bookingDao.findByTxnRef(txnRef);
                if (booking != null) {
                    bookingDao.cancelBooking(booking.getBookingId(), "VNPay payment not completed.");
                    ticketDao.markPaymentStatusByBooking(booking.getBookingId(), "failed",
                            "VNPay return failed: responseCode=" + (responseCode != null ? responseCode : "null"));
                }
            }
            response.sendRedirect(getFrontendUrl() + "/customer/book?result=failed");
        } catch (Exception exception) {
            throw new ServletException(exception);
        }
    }

    /**
     * Confirms mock VNPay payment.
     *
     * @param request HTTP request
     * @param response HTTP response
     * @throws IOException on I/O error
     * @throws ServletException on servlet error
     */
    private void handleConfirm(HttpServletRequest request, HttpServletResponse response)
            throws IOException, ServletException {
        if (!USE_MOCK_VNPAY) {
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "Mock payment is disabled.");
            return;
        }
        String txnRef = trim(request.getParameter("txnRef"));
        if (blank(txnRef)) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Missing transaction reference.");
            return;
        }
        try {
            Booking booking = bookingDao.findByTxnRef(txnRef);
            if (booking == null) {
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "Booking not found.");
                return;
            }
            TicketView ticket = ticketDao.createTicketForPaidBooking(
                    booking.getBookingId(), booking.getPaymentMethod(), calculateAmount(booking));
            if (ticket == null) {
                writeError(response, HttpServletResponse.SC_CONFLICT, "Unable to create ticket.");
                return;
            }
            sendConfirmationEmailAsync(booking.getBookingId(), ticket, calculateAmount(booking));
            response.getWriter().write(ticketJson(ticket));
        } catch (Exception exception) {
            throw new ServletException(exception);
        }
    }

    /**
     * Cancels an unfinished mock VNPay payment and releases its booking slot.
     */
    private void handleCancelPayment(HttpServletRequest request, HttpServletResponse response)
            throws IOException, ServletException {
        if (!USE_MOCK_VNPAY) {
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "Mock payment is disabled.");
            return;
        }
        String txnRef = trim(request.getParameter("txnRef"));
        if (blank(txnRef)) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Missing transaction reference.");
            return;
        }
        try {
            Booking booking = bookingDao.findByTxnRef(txnRef);
            if (booking == null) {
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "Booking not found.");
                return;
            }
            String status = booking.getStatus() == null ? "" : booking.getStatus();
            if ("canceled".equalsIgnoreCase(status) || "cancelled".equalsIgnoreCase(status)) {
                response.getWriter().write("{\"success\":true,\"message\":\"Payment canceled\"}");
                return;
            }
            if (!"active".equalsIgnoreCase(status)) {
                writeError(response, HttpServletResponse.SC_CONFLICT, "This payment can no longer be canceled.");
                return;
            }
            if (!bookingDao.cancelBooking(booking.getBookingId(), "Customer canceled VNPay payment.")) {
                writeError(response, HttpServletResponse.SC_CONFLICT, "Unable to cancel payment.");
                return;
            }
            response.getWriter().write("{\"success\":true,\"message\":\"Payment canceled\"}");
        } catch (Exception exception) {
            throw new ServletException(exception);
        }
    }

    /**
     * Returns ticket by transaction reference.
     *
     * @param request HTTP request
     * @param response HTTP response
     * @throws IOException on I/O error
     * @throws ServletException on servlet error
     */
    private void handleGetTicket(HttpServletRequest request, HttpServletResponse response)
            throws IOException, ServletException {
        String txnRef = trim(request.getParameter("ref"));
        if (blank(txnRef)) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Missing transaction reference.");
            return;
        }
        try {
            TicketView ticket = ticketDao.findByTxnRef(txnRef);
            if (ticket == null) {
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "Ticket not found.");
                return;
            }
            response.getWriter().write(ticketJson(ticket));
        } catch (Exception exception) {
            throw new ServletException(exception);
        }
    }

    /**
     * Returns a fee quote.
     *
     * @param request HTTP request
     * @param response HTTP response
     * @throws IOException on I/O error
     */
    private void handleQuote(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Integer vehicleTypeId = parseInteger(request.getParameter("vehicleType"));
        if (vehicleTypeId == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid vehicle type.");
            return;
        }
        try {
            PricingrulesJpaController.FeeBreakdown quote = calculateQuote(
                    vehicleTypeId, parseDate(request.getParameter("arrivalTime")),
                    parseDate(request.getParameter("departureTime")));
            response.getWriter().write("{\"success\":true,\"amount\":" + quote.finalAmount.longValue()
                    + ",\"baseAmount\":" + quote.baseAmount.longValue()
                    + ",\"baseFee\":" + quote.baseFee.longValue()
                    + ",\"extraHoursFee\":" + quote.extraHoursFee.longValue()
                    + ",\"peakSurcharge\":" + quote.peakSurcharge.longValue()
                    + ",\"overdueFee\":" + quote.overdueFee.longValue()
                    + ",\"discount\":" + quote.discount.longValue()
                    + ",\"pricingRuleId\":" + (quote.pricingRuleId != null ? quote.pricingRuleId : "null")
                    + ",\"rateRevision\":" + quote.rateRevision
                    + ",\"roundingMinutes\":" + quote.snapshotRoundingMinutes
                    + ",\"billedHours\":" + quote.billedHours
                    + ",\"billedDays\":" + quote.billedDays
                    + ",\"billedNights\":" + quote.billedNights
                    + ",\"currency\":\"VND\"}");
        } catch (Exception exception) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid arrival or departure time.");
        }
    }

    /** Returns whether the authenticated customer's vehicle is covered for the requested booking window. */
    private void handleMonthlyPassEligibility(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        Integer customerId = resolveCustomerId(request);
        if (customerId == null) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED,
                    "Please log in to check monthly-pass coverage.");
            return;
        }

        String licensePlate = trim(request.getParameter("licensePlate"));
        Integer vehicleType = parseInteger(request.getParameter("vehicleType"));
        if (blank(licensePlate) || vehicleType == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "License plate and vehicle type are required.");
            return;
        }

        try {
            Date arrival = parseDate(request.getParameter("arrivalTime"));
            Date departure = parseDate(request.getParameter("departureTime"));
            if (!departure.after(arrival)) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                        "Departure time must be after arrival time.");
                return;
            }
            MonthlyPass pass = findEligibleMonthlyPass(
                    customerId, licensePlate, vehicleType, arrival, departure);
            if (pass == null) {
                response.getWriter().write("{\"success\":true,\"eligible\":false}");
                return;
            }
            response.getWriter().write("{\"success\":true,\"eligible\":true,\"passId\":"
                    + pass.getPassId() + ",\"passCode\":\"" + escapeJson(pass.getPassCode())
                    + "\",\"endDate\":" + pass.getEndDate().getTime() + "}");
        } catch (Exception exception) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Unable to verify monthly-pass coverage for this booking period.");
        }
    }

    private MonthlyPass findEligibleMonthlyPass(Integer customerId, String licensePlate,
            Integer vehicleTypeId, Date arrival, Date departure) {
        if (customerId == null || vehicleTypeId == null || arrival == null || departure == null) {
            return null;
        }
        MonthlyPass pass = monthlyPassDao.findActiveByLicensePlate(licensePlate);
        if (pass == null || pass.getCustomer() == null || pass.getVehicleType() == null
                || pass.getStartDate() == null || pass.getEndDate() == null) {
            return null;
        }
        if (!customerId.equals(pass.getCustomer().getCustomerId())
                || !vehicleTypeId.equals(pass.getVehicleType().getVehicleTypeId())) {
            return null;
        }
        return pass.getStartDate().after(arrival) || pass.getEndDate().before(departure)
                ? null : pass;
    }

    /** Returns whether a vehicle already has an overlapping active booking. */
    private void handleVehicleConflict(HttpServletRequest request, HttpServletResponse response)
            throws IOException, ServletException {
        String licensePlate = trim(request.getParameter("licensePlate"));
        Integer vehicleType = parseInteger(request.getParameter("vehicleType"));
        if (blank(licensePlate) || vehicleType == null
                || !InputValidator.isValidLicensePlate(licensePlate, vehicleType)) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Enter a valid license plate.");
            return;
        }
        try {
            Date arrival = parseDate(request.getParameter("arrivalTime"));
            Date departure = parseDate(request.getParameter("departureTime"));
            if (!departure.after(arrival)) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid parking time window.");
                return;
            }
            boolean conflict = bookingDao.hasVehicleConflict(licensePlate, arrival, departure);
            response.getWriter().write("{\"success\":true,\"conflict\":" + conflict + "}");
        } catch (Exception exception) {
            throw new ServletException(exception);
        }
    }

    /**
     * Returns slot map.
     *
     * @param request HTTP request
     * @param response HTTP response
     * @throws IOException on I/O error
     * @throws ServletException on servlet error
     */
    private void handleGetSlots(HttpServletRequest request, HttpServletResponse response)
            throws IOException, ServletException {
        try {
            Date arrival = optionalDate(request.getParameter("arrivalTime"));
            Date departure = optionalDate(request.getParameter("departureTime"));
            if ((arrival == null) != (departure == null)) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Provide both arrival and departure time.");
                return;
            }
            if (arrival != null && !departure.after(arrival)) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Departure time must be after arrival time.");
                return;
            }
            bookingDao.expireAbandonedPayments(15);
            holdDao.expireSlotHolds();
            Integer ownHoldId = parseInteger(request.getParameter("holdId"));
            String ownHoldToken = trim(request.getParameter("holdToken"));
            List<String[]> slots = slotDao.getAllSlotsForMap(arrival, departure, ownHoldId, ownHoldToken);
            StringBuilder json = new StringBuilder("[");
            for (int i = 0; i < slots.size(); i++) {
                if (i > 0) json.append(',');
                String[] s = slots.get(i);
                json.append("{\"slotId\":").append(s[0])
                        .append(",\"slotCode\":\"").append(escapeJson(s[1]))
                        .append("\",\"slotType\":\"").append(escapeJson(s[2]))
                        .append("\",\"status\":\"").append(escapeJson(s[3]))
                        .append("\",\"areaCode\":\"").append(escapeJson(s[4]))
                        .append("\",\"mapLayout\":\"").append(escapeJson(s.length > 5 && s[5] != null ? s[5] : "STANDARD_CAR"))
                        .append("\",\"floorId\":\"").append(escapeJson(s.length > 6 ? s[6] : ""))
                        .append("\",\"floorName\":\"").append(escapeJson(s.length > 7 ? s[7] : ""))
                        .append("\",\"buildingName\":\"").append(escapeJson(s.length > 8 ? s[8] : "")).append("\"}");
            }
            response.getWriter().write(json.append(']').toString());
        } catch (Exception exception) {
            throw new ServletException(exception);
        }
    }

    /**
     * Auto-picks a batch of candidate slots for the selected vehicle type and
     * time window. The frontend walks through the batch and re-queries with
     * {@code exclude} when the batch is exhausted.
     */
    private void handleAutoPick(HttpServletRequest request, HttpServletResponse response)
            throws IOException, ServletException {
        Integer vehicleTypeId = parseInteger(request.getParameter("vehicleTypeId"));
        if (vehicleTypeId == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid vehicle type.");
            return;
        }
        try {
            Date arrival = parseDate(request.getParameter("arrivalTime"));
            Date departure = parseDate(request.getParameter("departureTime"));
            if (arrival == null || departure == null || !departure.after(arrival)) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                        "Valid arrival and departure time are required.");
                return;
            }
            int limit = readAutoPickSlotCount();
            List<Integer> exclude = new ArrayList<Integer>();
            String excludeParam = trim(request.getParameter("exclude"));
            if (!blank(excludeParam)) {
                for (String token : excludeParam.split(",")) {
                    Integer id = parseInteger(token);
                    if (id != null) exclude.add(id);
                }
            }
            List<Object[]> candidates = slotDao.findAutoPickSlots(
                    vehicleTypeId, arrival, departure, exclude, limit);
            StringBuilder json = new StringBuilder("{\"success\":true,\"candidates\":[");
            for (int i = 0; i < candidates.size(); i++) {
                if (i > 0) json.append(',');
                Object[] row = candidates.get(i);
                json.append("{\"slotId\":").append(row[0])
                    .append(",\"slotCode\":\"").append(escapeJson(row[1] == null ? "" : row[1].toString()))
                    .append("\",\"areaCode\":\"").append(escapeJson(row[2] == null ? "" : row[2].toString()))
                    .append("\",\"floorId\":").append(row[3] == null ? "null" : row[3].toString())
                    .append(",\"floorName\":\"").append(escapeJson(row[4] == null ? "" : row[4].toString()))
                    .append("\",\"buildingName\":\"").append(escapeJson(row[5] == null ? "" : row[5].toString()))
                    .append("\",\"slotType\":\"").append(escapeJson(row[6] == null ? "" : row[6].toString()))
                    .append("\"}");
            }
            json.append("],\"exhausted\":").append(candidates.size() < limit).append('}');
            response.getWriter().write(json.toString());
        } catch (Exception exception) {
            throw new ServletException(exception);
        }
    }

    private int readAutoPickSlotCount() {
        try {
            String value = JpaFactory.getSystemConfigController().getValue("AUTO_PICK_SLOT_COUNT");
            if (value != null && !value.trim().isEmpty()) {
                return Math.max(1, Integer.parseInt(value.trim()));
            }
        } catch (Exception ignored) { /* fallback below */ }
        return 5;
    }

    /**
     * Validates whether a specific slot is still available considering the buffer.
     * Called when the user clicks "Continue" from the slot selection step.
     * Returns a user-readable reason when unavailable.
     */
    private void handleValidateSlot(HttpServletRequest request, HttpServletResponse response)
            throws IOException, ServletException {
        try {
            Integer slotId = parseInteger(request.getParameter("slotId"));
            String slotCode = trim(request.getParameter("slotCode"));
            Date arrival = parseDate(request.getParameter("arrivalTime"));
            Date departure = parseDate(request.getParameter("departureTime"));
            if (slotId == null || arrival == null || departure == null) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                        "slotId, arrivalTime, and departureTime are required.");
                return;
            }
            if (!departure.after(arrival)) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                        "Departure time must be after arrival time.");
                return;
            }

            Parkingslot slot = slotDao.findParkingslot(slotId);
            if (slot == null) {
                response.getWriter().write(
                        "{\"available\":false,\"reason\":\"This parking space no longer exists.\"}");
                return;
            }
            if ("maintenance".equalsIgnoreCase(slot.getStatus())
                    || "out of service".equalsIgnoreCase(slot.getStatus())) {
                response.getWriter().write(
                        "{\"available\":false,\"reason\":\"This parking space is currently out of service.\"}");
                return;
            }

            int bufferMin = 5;
            try {
                String bufStr = JpaFactory.getSystemConfigController()
                        .getValue("BOOKING_TURNAROUND_BUFFER_MINUTES");
                if (bufStr != null && !bufStr.trim().isEmpty()) {
                    bufferMin = Math.max(0, Integer.parseInt(bufStr.trim()));
                }
            } catch (Exception e) { /* fallback */ }

            EntityManager em = JpaFactory.getEntityManagerFactory().createEntityManager();
            try {
                Number conflicts = (Number) em.createNativeQuery(
                        "SELECT COUNT(1) FROM dbo.Booking WITH (UPDLOCK, HOLDLOCK) WHERE slot_id = ? "
                        + "AND LOWER(LTRIM(RTRIM(status))) IN ('active','occupied','pending-approval','needs-review') "
                        + "AND target_time < DATEADD(minute, ?, ?) "
                        + "AND DATEADD(minute, -?, ?) < COALESCE(departure_time, DATEADD(hour, 2, target_time))")
                        .setParameter(1, slotId)
                        .setParameter(2, bufferMin)
                        .setParameter(3, departure)
                        .setParameter(4, bufferMin)
                        .setParameter(5, arrival)
                        .getSingleResult();
                if (conflicts != null && conflicts.longValue() > 0L) {
                    String displayCode = (slotCode != null && !slotCode.isEmpty())
                            ? slotCode : "Slot #" + slotId;
                    response.getWriter().write(
                            "{\"available\":false,\"reason\":\""
                            + escapeJson(displayCode + " has just been booked by another customer "
                            + "for a time that overlaps with yours. "
                            + "Please choose a different space or adjust your times "
                            + "so there is at least " + bufferMin + " minutes between bookings.")
                            + "\"}");
                    return;
                }
            } finally {
                em.close();
            }

            response.getWriter().write(
                    "{\"available\":true,\"message\":\"This parking space is available for your selected time.\"}");
        } catch (Exception exception) {
            throw new ServletException(exception);
        }
    }

    /**
     * Acquires a slot hold.
     *
     * @param request HTTP request
     * @param response HTTP response
     * @throws IOException on I/O error
     * @throws ServletException on servlet error
     */
    private void handleAcquireHold(HttpServletRequest request, HttpServletResponse response)
            throws IOException, ServletException {
        Integer slotId = parseInteger(request.getParameter("slotId"));
        String holdToken = trim(request.getParameter("holdToken"));
        if (slotId == null || blank(holdToken)) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid slot or missing hold token.");
            return;
        }
        try {
            Date arrival = parseDate(request.getParameter("targetTime"));
            Date departure = parseDate(request.getParameter("departureTime"));
            int bookingLead = getBookingLeadMinutes();
            Date earliestArrival = new Date(System.currentTimeMillis() + bookingLead * 60_000L);
            if (arrival.before(earliestArrival) || !departure.after(arrival)) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                        "Please book at least " + bookingLead
                        + " minutes before arrival and choose a later departure time.");
                return;
            }
            SlotHoldResult hold = holdDao.acquireSlotHold(slotId, arrival, departure, holdToken, SLOT_HOLD_MINUTES);
            if (!hold.isSuccess()) {
                writeError(response, HttpServletResponse.SC_CONFLICT, hold.getMessage());
                return;
            }
            response.getWriter().write("{\"success\":true,\"holdId\":" + hold.getHoldId()
                    + ",\"holdUntil\":\"" + escapeJson(hold.getHoldUntil())
                    + "\",\"message\":\"Slot reserved while you complete the form.\"}");
        } catch (Exception exception) {
            throw new ServletException(exception);
        }
    }

    /**
     * Releases a slot hold.
     *
     * @param request HTTP request
     * @param response HTTP response
     * @throws IOException on I/O error
     */
    private void handleReleaseHold(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Integer holdId = parseInteger(request.getParameter("holdId"));
        if (holdId == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid hold id.");
            return;
        }
        boolean released = holdDao.releaseSlotHold(holdId, request.getParameter("holdToken"),
                defaultValue(request.getParameter("reason"), "released by customer"));
        response.getWriter().write("{\"success\":" + released + "}");
    }

    /**
     * Renews a slot hold.
     *
     * @param request HTTP request
     * @param response HTTP response
     * @throws IOException on I/O error
     */
    private void handleRenewHold(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Integer holdId = parseInteger(request.getParameter("holdId"));
        if (holdId == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid hold id.");
            return;
        }
        boolean renewed = holdDao.renewSlotHold(holdId, request.getParameter("holdToken"), SLOT_HOLD_MINUTES);
        if (!renewed) {
            writeError(response, HttpServletResponse.SC_CONFLICT,
                    "Your slot hold has expired. Please select again.");
            return;
        }
        response.getWriter().write("{\"success\":true}");
    }

    /**
     * Calculates a fee quote.
     *
     * @param vehicleTypeId vehicle type id
     * @param arrival arrival time
     * @param departure departure time
     * @return fee breakdown
     */
    private PricingrulesJpaController.FeeBreakdown calculateQuote(int vehicleTypeId, Date arrival, Date departure) {
        return pricingDao.calculateFee(vehicleTypeId, arrival, departure, null, JpaFactory.getSystemConfigController());
    }

    /**
     * Calculates amount from raw values.
     *
     * @param vehicleTypeId vehicle type id
     * @param arrival arrival time
     * @param departure departure time
     * @return amount
     */
    private long calculateAmount(int vehicleTypeId, Date arrival, Date departure) {
        return calculateQuote(vehicleTypeId, arrival, departure).finalAmount.longValue();
    }

    /**
     * Calculates amount from booking.
     *
     * @param booking booking
     * @return amount
     */
    private long calculateAmount(Booking booking) {
        return calculateAmount(booking.getVehicleTypeId().getVehicleTypeId(),
                booking.getTargetTime(), booking.getDepartureTime());
    }

    /**
     * Builds mock payment URL.
     *
     * @param amount payment amount
     * @param txnRef transaction reference
     * @param customerName customer name
     * @return mock URL
     */
    private String buildMockPaymentUrl(long amount, String txnRef, String customerName) throws IOException {
        return "/customer/mock-vnpay?amount=" + amount
                + "&txnRef=" + txnRef + "&customerName=" + urlEncode(customerName);
    }

    /**
     * Parses required date.
     *
     * @param value raw date value
     * @return date
     */
    private Date parseDate(String value) {
        LocalDateTime local = parseDateTimeSafely(value);
        return Date.from(local.atZone(ZoneId.systemDefault()).toInstant());
    }

    /**
     * Parses optional date.
     *
     * @param value raw date value
     * @return date or null
     */
    private Date optionalDate(String value) {
        return blank(value) ? null : parseDate(value);
    }

    /**
     * Parses date-time string.
     *
     * @param value raw value
     * @return local date time
     */
    private LocalDateTime parseDateTimeSafely(String value) {
        if (blank(value)) throw new DateTimeParseException("Missing date", "", 0);
        return LocalDateTime.parse(value.trim().replace(" ", "T").replaceAll("\\.\\d+$", ""));
    }

    /**
     * Serializes ticket view.
     *
     * @param ticket ticket view
     * @return JSON body
     */
    private String ticketJson(TicketView ticket) {
        return "{\"success\":true,\"ticketId\":" + ticket.getTicketId()
                + ",\"bookingId\":" + ticket.getBookingId()
                + ",\"qrText\":\"" + escapeJson(ticket.getQrText())
                + "\",\"slot\":\"" + escapeJson(ticket.getSlotCode())
                + "\",\"status\":\"" + escapeJson(ticket.getStatus()) + "\"}";
    }

    /**
     * Prepares JSON response headers.
     *
     * @param response HTTP response
     */
    private void prepareJson(HttpServletResponse response) {
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Access-Control-Allow-Origin", "*");
    }

    /**
     * Writes an error response.
     *
     * @param response HTTP response
     * @param status HTTP status
     * @param message message
     * @throws IOException on I/O error
     */
    private void writeError(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.getWriter().write("{\"success\":false,\"message\":\"" + escapeJson(message) + "\"}");
    }

    private boolean isVNPay(String paymentMethod) {
        return "VNPay".equalsIgnoreCase(paymentMethod)
                || "VNPay_Sandbox".equalsIgnoreCase(paymentMethod);
    }
    private void sendConfirmationEmailAsync(final int bookingId, final TicketView ticket, final long amount) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    dto.Booking details = bookingDao.findBookingDetails(bookingId);
                    if (details != null) {
                        utils.GmailNotifier.sendBookingConfirmation(details, ticket, amount);
                    }
                } catch (Exception e) {
                    java.util.logging.Logger.getLogger(PaymentController.class.getName())
                            .log(java.util.logging.Level.SEVERE, "Failed to send email confirmation: " + e.getMessage(), e);
                }
            }
        }).start();
    }

    private boolean blank(String value) { return value == null || value.trim().isEmpty(); }
    private String trim(String value) { return value == null ? null : value.trim(); }
    private String defaultValue(String value, String fallback) { return blank(value) ? fallback : value.trim(); }
    private boolean samePhone(String first, String second) {
        if (blank(first) || blank(second)) return false;
        return first.replaceAll("[^0-9]", "").equals(second.replaceAll("[^0-9]", ""));
    }
    private Integer resolveCustomerId(HttpServletRequest request) {
        String authorization = request.getHeader("Authorization");
        if (authorization != null && authorization.startsWith("Bearer ")) {
            String token = authorization.substring(7).trim();
            Integer customerId = customerSessions.getCustomerIdByToken(token);
            if (customerId != null) {
                customerSessions.touchToken(token);
                return customerId;
            }
        }

        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if ("SP_CUST_AUTH".equals(cookie.getName())) {
                    String token = cookie.getValue();
                    Integer customerId = customerSessions.getCustomerIdByToken(token);
                    if (customerId != null) {
                        customerSessions.touchToken(token);
                        return customerId;
                    }
                }
            }
        }
        return null;
    }
    private Integer parseInteger(String value) { try { return blank(value) ? null : Integer.valueOf(value.trim()); } catch (Exception e) { return null; } }
    private long parseLong(String value, long fallback) { try { return Long.parseLong(value); } catch (Exception e) { return fallback; } }
    private String escapeJson(String value) { return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\r", "\\r").replace("\n", "\\n"); }
    private String urlEncode(String value) throws IOException { return URLEncoder.encode(value, StandardCharsets.UTF_8.name()); }

    private String buildReturnUrl(HttpServletRequest request) {
        StringBuilder url = new StringBuilder();
        url.append(request.getScheme()).append("://").append(request.getServerName());
        int port = request.getServerPort();
        if (port > 0 && port != 80 && port != 443) url.append(":").append(port);
        return url.append(request.getContextPath()).append("/api/v1/payment/return").toString();
    }

    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (blank(ip)) ip = request.getHeader("X-Real-IP");
        if (blank(ip)) ip = request.getRemoteAddr();
        if (blank(ip) || "0:0:0:0:0:0:0:1".equals(ip) || "::1".equals(ip)) return "127.0.0.1";
        int comma = ip.indexOf(',');
        return (comma >= 0 ? ip.substring(0, comma) : ip).trim();
    }

    private String getFrontendUrl() {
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

}
