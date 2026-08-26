package controller.payment;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.Date;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dao.TicketJpaController.TicketView;
import dto.Booking;
import dto.Customer;
import dto.MonthlyPass;
import dto.Parkingslot;
import dto.Vehicletype;
import utils.InputValidator;
import utils.VNPayService;

/**
 * Creates a booking and either starts VNPay or creates a cash/monthly-pass ticket.
 */
@WebServlet(name = "PaymentCreateController", urlPatterns = { "/api/v1/payment/create" })
public class PaymentCreateController extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        PaymentSupport.prepareJson(response);

        if (PaymentSupport.isRateLimitedPaymentAction("/create", request)) {
            response.setStatus(429);
            response.getWriter().write("{\"success\":false,\"error\":\"RATE_LIMIT_EXCEEDED\","
                    + "\"message\":\"Too many payment attempts. Please wait a moment and try again.\"}");
            return;
        }

        String customerName = PaymentSupport.trim(request.getParameter("customerName"));
        String customerEmail = PaymentSupport.trim(request.getParameter("customerEmail"));
        String licensePlate = PaymentSupport.trim(request.getParameter("licensePlate"));
        Integer vehicleType = PaymentSupport.parseInteger(request.getParameter("vehicleType"));
        Integer slotId = PaymentSupport.parseInteger(request.getParameter("slotId"));
        Integer holdId = PaymentSupport.parseInteger(request.getParameter("holdId"));
        String holdToken = PaymentSupport.trim(request.getParameter("holdToken"));
        String paymentMethod = PaymentSupport.defaultValue(request.getParameter("paymentMethod"), "Cash");
        boolean monthlyPassRequested = Boolean.parseBoolean(
                PaymentSupport.defaultValue(request.getParameter("monthlyPassRequested"), "false"));

        if (PaymentSupport.captchaEnabled()) {
            String captchaToken = PaymentSupport.trim(request.getParameter("captchaToken"));
            String captchaAnswer = PaymentSupport.trim(request.getParameter("captchaAnswer"));
            if (PaymentSupport.blank(captchaToken) || PaymentSupport.blank(captchaAnswer)
                    || !utils.CaptchaStore.getInstance().verifyCaptcha(captchaToken, captchaAnswer)) {
                PaymentSupport.writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                        "Incorrect or expired security code (CAPTCHA).");
                return;
            }
        }

        if (PaymentSupport.blank(customerName) || PaymentSupport.blank(customerEmail)
                || PaymentSupport.blank(licensePlate) || vehicleType == null || slotId == null) {
            PaymentSupport.writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Missing fields.");
            return;
        }
        if (!InputValidator.isValidVietnameseName(customerName)) {
            PaymentSupport.writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Full Name must contain only letters and spaces.");
            return;
        }
        if (!customerEmail.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            PaymentSupport.writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Email must be valid.");
            return;
        }
        if (!InputValidator.isValidLicensePlate(licensePlate, vehicleType)) {
            String example = vehicleType.intValue() == 1 ? "59-C1 12345 or 59-AA 12345" : "59A-12345";
            PaymentSupport.writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "License plate does not match the selected vehicle type. Use Vietnamese format, e.g. "
                            + example + ".");
            return;
        }

        if (!service.VehicleService.getInstance().isPlateApproved(licensePlate)) {
            PaymentSupport.writeError(response, HttpServletResponse.SC_FORBIDDEN,
                    "This temporary license plate is awaiting Manager approval.");
            return;
        }

        Date targetTime;
        Date departureTime;
        try {
            targetTime = PaymentSupport.parseDate(request.getParameter("targetTime"));
            departureTime = PaymentSupport.parseDate(request.getParameter("departureTime"));
            int bookingLead = PaymentSupport.getBookingLeadMinutes();
            Date earliestArrival = new Date(System.currentTimeMillis() + bookingLead * 60_000L);
            if (targetTime.before(earliestArrival)) {
                PaymentSupport.writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                        "Please book at least " + bookingLead + " minutes before arrival.");
                return;
            }
            if (!departureTime.after(targetTime)) {
                PaymentSupport.writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                        "Departure time must be after arrival time.");
                return;
            }
        } catch (Exception exception) {
            PaymentSupport.writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Arrival and departure time are required.");
            return;
        }

        Integer authenticatedCustomerId = PaymentSupport.resolveCustomerId(request);

        MonthlyPass coveringPass = null;
        if (monthlyPassRequested) {
            if (authenticatedCustomerId == null) {
                PaymentSupport.writeError(response, HttpServletResponse.SC_UNAUTHORIZED,
                        "Please log in again to use your monthly pass.");
                return;
            }
            coveringPass = PaymentSupport.findEligibleMonthlyPass(authenticatedCustomerId, licensePlate,
                    vehicleType, targetTime, departureTime);
            if (coveringPass == null) {
                response.setStatus(HttpServletResponse.SC_CONFLICT);
                response.getWriter().write("{\"success\":false,\"errorCode\":\"MONTHLY_PASS_NOT_ELIGIBLE\","
                        + "\"message\":\"The selected vehicle is no longer covered by an active monthly pass for this booking period.\"}");
                return;
            }
            Customer passCustomer = coveringPass.getCustomer();
            if (passCustomer == null || !customerEmail.equalsIgnoreCase(PaymentSupport.trim(passCustomer.getEmail()))) {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                response.getWriter().write("{\"success\":false,\"errorCode\":\"MONTHLY_PASS_ACCOUNT_MISMATCH\","
                        + "\"message\":\"Use the email registered to this monthly pass.\"}");
                return;
            }

            if (coveringPass.getPlan() != null && coveringPass.getPlan().getArea() != null) {
                dto.Parkingslot slotObj = PaymentSupport.slotDao().findParkingslot(slotId);
                if (slotObj != null && slotObj.getAreaId() != null
                        && !coveringPass.getPlan().getArea().getAreaId().equals(slotObj.getAreaId().getAreaId())) {
                    response.setStatus(HttpServletResponse.SC_CONFLICT);
                    response.getWriter().write("{\"success\":false,\"errorCode\":\"MONTHLY_PASS_ZONE_MISMATCH\","
                            + "\"message\":\"Your monthly pass is restricted to designated zone "
                            + PaymentSupport.escapeJson(coveringPass.getPlan().getArea().getAreaCode())
                            + " and cannot be used for this slot.\"}");
                    return;
                }
            }
        }

        boolean emailBlacklisted = PaymentSupport.blacklistDao().isEmailBlacklisted(customerEmail);
        boolean licensePlateBlacklisted = PaymentSupport.blacklistDao().isLicensePlateBlacklisted(licensePlate);
        boolean accountBlacklisted = PaymentSupport.blacklistDao().isCustomerAccountBlacklisted(
                authenticatedCustomerId, customerEmail);
        if (emailBlacklisted || licensePlateBlacklisted || accountBlacklisted) {
            String message = accountBlacklisted && !emailBlacklisted && !licensePlateBlacklisted
                    ? "This customer account contains a blacklisted email address or license plate"
                    : emailBlacklisted && licensePlateBlacklisted
                            ? "Mail and license plate are blacklisted"
                            : emailBlacklisted ? "Mail is blacklisted" : "License plate is blacklisted";
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.getWriter().write("{\"success\":false,\"errorCode\":\"BLACKLISTED_CUSTOMER\","
                    + "\"message\":\"" + message + "\"}");
            return;
        }

        // Guests must not book a license plate that is registered to a customer
        // account. The plate owner must sign in to use their registered vehicle.
        if (authenticatedCustomerId == null
                && PaymentSupport.vehicleDao().findRegisteredByPlate(licensePlate) != null) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.getWriter().write("{\"success\":false,\"errorCode\":\"REGISTERED_PLATE_REQUIRES_LOGIN\","
                    + "\"message\":\"This license plate is registered to a customer account. "
                    + "Please log in to book with this vehicle.\"}");
            return;
        }

        try {
            PaymentSupport.bookingDao().expireAbandonedPayments(15);
            PaymentSupport.holdDao().expireSlotHolds();
            Booking booking = new Booking();
            booking.setCustomerName(customerName);
            booking.setCustomerEmail(customerEmail);
            Customer account = coveringPass != null ? coveringPass.getCustomer()
                    : PaymentSupport.customerDao().findByEmail(customerEmail);
            if (authenticatedCustomerId != null) {
                Customer authAccount = PaymentSupport.customerDao().findCustomer(authenticatedCustomerId);
                if (authAccount != null) {
                    account = authAccount;
                }
            }
            if (account != null) {
                booking.setCustomer(account);
            }
            booking.setSourceType("CUSTOMER");
            booking.setLicensePlate(licensePlate.toUpperCase());
            booking.setVehicleTypeId(new Vehicletype(vehicleType));
            booking.setSlotId(new Parkingslot(slotId));
            booking.setTargetTime(targetTime);
            booking.setDepartureTime(departureTime);
            booking.setPaymentMethod(coveringPass != null ? "Monthly Pass"
                    : PaymentSupport.isVNPay(paymentMethod) ? "VNPay" : paymentMethod);
            booking.setVnpayTxnRef(coveringPass == null && PaymentSupport.isVNPay(paymentMethod)
                    ? "TEMP-" + System.currentTimeMillis() : null);
            booking.setStatus("active");
            booking.setOverstayPenalty(BigDecimal.ZERO);
            booking.setCreatedAt(new Date());

            int bookingId = PaymentSupport.bookingDao().createAdvanceBooking(booking, holdId, holdToken);
            if (bookingId == -6) {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                response.getWriter().write("{\"success\":false,\"errorCode\":\"BLACKLISTED_CUSTOMER\","
                        + "\"message\":\"This email address or license plate is not allowed to make a booking. "
                        + "Please contact parking staff.\"}");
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
                        + "\"message\":\"You have reached the maximum active bookings limit (5). "
                        + "Please complete or cancel existing bookings.\"}");
                return;
            }
            if (bookingId == -5) {
                response.setStatus(HttpServletResponse.SC_CONFLICT);
                response.getWriter().write("{\"success\":false,\"errorCode\":\"RESTRICTED_BY_NO_SHOW\","
                        + "\"message\":\"Your account is temporarily restricted from making bookings due to "
                        + "multiple no-shows.\"}");
                return;
            }
            if (bookingId <= 0) {
                PaymentSupport.writeError(response, HttpServletResponse.SC_CONFLICT,
                        "That slot was just taken. Please pick another one.");
                return;
            }
            booking.setBookingId(bookingId);

            long amount = coveringPass != null ? 0L
                    : PaymentSupport.calculateAmount(vehicleType, targetTime, departureTime);
            if (coveringPass == null && PaymentSupport.isVNPay(paymentMethod) && amount < 10000L && amount > 0L) {
                amount = 10000L;
            }
            if (coveringPass != null) {
                TicketView ticket = PaymentSupport.ticketDao().createTicketForMonthlyPass(
                        bookingId, coveringPass.getPassId());
                if (ticket == null) {
                    PaymentSupport.writeError(response, HttpServletResponse.SC_CONFLICT,
                            "Unable to create monthly-pass ticket.");
                    return;
                }
                PaymentSupport.sendConfirmationEmailAsync(bookingId, ticket, 0L);
                response.getWriter().write("{\"success\":true,\"bookingId\":" + bookingId
                        + ",\"ticketId\":" + ticket.getTicketId()
                        + ",\"qrText\":\"" + PaymentSupport.escapeJson(ticket.getQrText())
                        + "\",\"amount\":0,\"monthlyPass\":true,\"passCode\":\""
                        + PaymentSupport.escapeJson(coveringPass.getPassCode())
                        + "\",\"message\":\"Booking confirmed with monthly pass\"}");
                return;
            }
            if (PaymentSupport.isVNPay(paymentMethod)) {
                String txnRef = VNPayService.generateTxnRef(bookingId);
                PaymentSupport.bookingDao().updateTxnRef(bookingId, txnRef);
                String paymentUrl = VNPayService.buildPaymentUrl(amount, txnRef,
                        "SmartParking booking " + bookingId,
                        PaymentSupport.buildReturnUrl(request), PaymentSupport.getClientIp(request));
                response.getWriter().write("{\"success\":true,\"bookingId\":" + bookingId
                        + ",\"txnRef\":\"" + PaymentSupport.escapeJson(txnRef) + "\",\"amount\":" + amount
                        + ",\"paymentUrl\":\"" + PaymentSupport.escapeJson(paymentUrl) + "\"}");
                return;
            }

            TicketView ticket = PaymentSupport.ticketDao().createTicketForBooking(bookingId, paymentMethod,
                    amount, false);
            if (ticket == null) {
                PaymentSupport.writeError(response, HttpServletResponse.SC_CONFLICT, "Unable to create ticket.");
                return;
            }
            PaymentSupport.sendConfirmationEmailAsync(bookingId, ticket, amount);
            response.getWriter().write("{\"success\":true,\"bookingId\":" + bookingId
                    + ",\"ticketId\":" + ticket.getTicketId()
                    + ",\"qrText\":\"" + PaymentSupport.escapeJson(ticket.getQrText())
                    + "\",\"message\":\"Booking confirmed successfully\"}");
        } catch (Exception exception) {
            java.util.logging.Logger.getLogger(PaymentCreateController.class.getName())
                    .log(java.util.logging.Level.SEVERE, "Unable to create booking", exception);
            PaymentSupport.writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to create booking. Please try again.");
        }
    }

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");
        response.setStatus(HttpServletResponse.SC_OK);
    }
}
