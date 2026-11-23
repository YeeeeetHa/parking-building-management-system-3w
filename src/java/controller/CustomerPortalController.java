package controller;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import javax.persistence.EntityManager;
import javax.persistence.EntityTransaction;
import javax.servlet.ServletException;
import javax.servlet.annotation.MultipartConfig;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.Part;

import com.google.gson.JsonObject;

import controller.booking.BookingBaseServlet;
import dao.BlacklistJpaController;
import dao.BlacklistJpaController.BlacklistRecord;
import dao.BookingJpaController;
import dao.CustomerJpaController;
import dao.MonthlyPassJpaController;
import dao.TicketJpaController;
import dao.VehicleJpaController;
import dto.Booking;
import dto.Building;
import dto.Customer;
import dto.Floor;
import dto.MonthlyPass;
import dto.OperationalException;
import dto.Parkingslot;
import dto.Vehicle;
import dto.VehicleOwnershipHistory;
import service.VehicleService;
import utils.GmailNotifier;
import utils.HelperUtils;
import utils.InputValidator;
import utils.JpaFactory;
import utils.JsonResponse;
import utils.OtpStore;
import utils.PasswordUtils;
import utils.RateLimiter;

/**
 * CustomerPortalController — authenticated customer portal APIs under {@code /api/v1/customer/*}.
 *
 * <p>Authentication ({@code SP_CUST_AUTH}) is enforced upstream by {@code ApiAuthFilter}.</p>
 *
 * <ul>
 *   <li>{@code GET  /api/v1/customer/profile} — get customer profile</li>
 *   <li>{@code PUT  /api/v1/customer/profile} — update customer profile (email requires OTP)</li>
 *   <li>{@code POST /api/v1/customer/profile/email-otp} — send email-change OTP</li>
 *   <li>{@code PUT  /api/v1/customer/password} — change customer password</li>
 *   <li>{@code GET  /api/v1/customer/bookings} — list customer bookings (or filtered tracking with {@code ?q=})</li>
 *   <li>{@code GET  /api/v1/customer/bookings/{id}/qr} — fetch QR details for owned booking</li>
 *   <li>{@code POST /api/v1/customer/bookings/{id}/cancel} — self-service cancel for owned booking</li>
 *   <li>{@code GET  /api/v1/customer/vehicles} — list registered vehicles</li>
 *   <li>{@code POST /api/v1/customer/vehicles} — register a vehicle (multipart/form-data)</li>
 *   <li>{@code PUT  /api/v1/customer/vehicles/{id}} — update vehicle plate/model/color</li>
 *   <li>{@code DELETE /api/v1/customer/vehicles/{id}} — unlink/delete vehicle</li>
 *   <li>{@code GET  /api/v1/customer/vehicle-alerts} — plate approval &amp; ownership dispute notices</li>
 * </ul>
 */
@WebServlet(name = "CustomerPortalController", urlPatterns = {
        "/api/v1/customer/profile",
        "/api/v1/customer/profile/email-otp",
        "/api/v1/customer/password",
        "/api/v1/customer/bookings",
        "/api/v1/customer/bookings/*",
        "/api/v1/customer/vehicles",
        "/api/v1/customer/vehicles/*",
        "/api/v1/customer/vehicle-alerts" })
@MultipartConfig(
        fileSizeThreshold = 1024 * 1024 * 2,
        maxFileSize = 1024 * 1024 * 10,
        maxRequestSize = 1024 * 1024 * 50)
public class CustomerPortalController extends BaseHttpServlet {

    private static final long serialVersionUID = 1L;
    private static final SecureRandom OTP_RANDOM = new SecureRandom();

    private final CustomerJpaController customerDao = JpaFactory.get(CustomerJpaController.class);
    private final BookingJpaController bookingDao = JpaFactory.get(BookingJpaController.class);
    private final BlacklistJpaController blacklistDao = JpaFactory.get(BlacklistJpaController.class);
    private final VehicleJpaController vehicleDao = JpaFactory.get(VehicleJpaController.class);
    private final MonthlyPassJpaController monthlyPassDao = JpaFactory.get(MonthlyPassJpaController.class);
    private final TicketJpaController ticketDao = JpaFactory.get(TicketJpaController.class);

    @Override
    protected String getAllowedMethods() {
        return "GET, POST, PUT, DELETE, OPTIONS";
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        JsonResponse.prepare(response);
        Customer customer = requireActiveCustomer(request, response);
        if (customer == null) return;

        String path = apiPath(request);
        if ("/api/v1/customer/profile".equals(path)) {
            JsonResponse.ok(response, "customer", customerPayload(customer));
        } else if ("/api/v1/customer/bookings".equals(path)) {
            String query = HelperUtils.trim(request.getParameter("q"));
            if (HelperUtils.blank(query)) {
                query = HelperUtils.trim(request.getParameter("query"));
            }
            if (!HelperUtils.blank(query)) {
                handleAccountTrack(response, customer, query);
            } else {
                handleCustomerBookings(response, customer);
            }
        } else if (path.startsWith("/api/v1/customer/bookings/")) {
            String[] segs = pathSegments(request);
            if (segs.length == 2 && "qr".equals(segs[1])) {
                handleBookingQr(response, customer, parsePositiveInt(segs[0]));
            } else {
                JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Unknown booking endpoint.");
            }
        } else if ("/api/v1/customer/vehicles".equals(path)) {
            handleCustomerVehicles(response, customer);
        } else if ("/api/v1/customer/vehicle-alerts".equals(path)) {
            handleVehicleAlerts(response, customer);
        } else {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Unknown customer endpoint.");
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        JsonResponse.prepare(response);
        request.setCharacterEncoding("UTF-8");
        Customer customer = requireActiveCustomer(request, response);
        if (customer == null) return;

        String path = apiPath(request);
        if ("/api/v1/customer/profile/email-otp".equals(path)) {
            handleSendChangeEmailOtp(request, response, customer);
        } else if ("/api/v1/customer/vehicles".equals(path)) {
            handleRegisterVehicle(request, response, customer);
        } else if (path.startsWith("/api/v1/customer/bookings/")) {
            String[] segs = pathSegments(request);
            if (segs.length == 2 && "cancel".equals(segs[1])) {
                handleCancelOwnedBooking(response, customer, parsePositiveInt(segs[0]));
            } else {
                JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Unknown booking action.");
            }
        } else {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Unknown customer action.");
        }
    }

    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        JsonResponse.prepare(response);
        request.setCharacterEncoding("UTF-8");
        Customer customer = requireActiveCustomer(request, response);
        if (customer == null) return;

        String path = apiPath(request);
        if ("/api/v1/customer/profile".equals(path)) {
            handleUpdateProfile(request, response, customer);
        } else if ("/api/v1/customer/password".equals(path)) {
            handleChangePassword(request, response, customer);
        } else if ("/api/v1/customer/vehicles".equals(path) || path.startsWith("/api/v1/customer/vehicles/")) {
            handleUpdateVehicle(request, response, customer);
        } else {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Unknown PUT endpoint.");
        }
    }

    @Override
    protected void doDelete(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        JsonResponse.prepare(response);
        Customer customer = requireActiveCustomer(request, response);
        if (customer == null) return;

        String path = apiPath(request);
        if ("/api/v1/customer/vehicles".equals(path) || path.startsWith("/api/v1/customer/vehicles/")) {
            handleDeleteVehicle(request, response, customer);
        } else {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Unknown DELETE endpoint.");
        }
    }

    private Customer requireActiveCustomer(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        Integer customerId = resolveCustomerId(request);
        if (customerId == null) {
            JsonResponse.error(response, HttpServletResponse.SC_UNAUTHORIZED, "Unauthenticated session.");
            return null;
        }
        Customer cust = customerDao.findCustomer(customerId);
        if (cust == null || !"ACTIVE".equalsIgnoreCase(cust.getStatus())) {
            JsonResponse.error(response, HttpServletResponse.SC_FORBIDDEN,
                    "Account is disabled or no longer exists.");
            return null;
        }
        return cust;
    }

    // ── Profile & Password ───────────────────────────────────────────────────

    private void handleUpdateProfile(HttpServletRequest request, HttpServletResponse response, Customer cust)
            throws IOException {
        String rawBody = readBody(request);
        JsonObject json = parseJsonObject(rawBody);
        Map<String, String> form = parseFormBody(rawBody);

        String name = extractParam(request, json, form, "name");
        String email = extractParam(request, json, form, "email");
        String identityCard = extractParam(request, json, form, "identityCard");
        String address = extractParam(request, json, form, "address");

        if (name != null && name.trim().isEmpty()) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Name cannot be empty.");
            return;
        }
        if (email != null && email.trim().isEmpty()) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Email cannot be empty.");
            return;
        }

        if (email != null) {
            String cleanEmail = email.trim().toLowerCase(Locale.ROOT);
            if (!cleanEmail.equals(cust.getEmail().trim().toLowerCase(Locale.ROOT))) {
                String otp = extractParam(request, json, form, "otp");
                if (otp == null || otp.trim().isEmpty()) {
                    JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                            "Verification code (OTP) is required to change your email address.");
                    return;
                }
                OtpStore.VerifyResult otpResult = OtpStore.verify(
                        "change-email:" + cust.getEmail().trim().toLowerCase(Locale.ROOT) + ":" + cleanEmail,
                        otp.trim());
                if (otpResult == OtpStore.VerifyResult.EXPIRED) {
                    JsonResponse.error(response, HttpServletResponse.SC_UNAUTHORIZED,
                            "Verification code has expired. Please request a new code.");
                    return;
                } else if (otpResult != OtpStore.VerifyResult.VALID) {
                    JsonResponse.error(response, HttpServletResponse.SC_UNAUTHORIZED, "Invalid verification code.");
                    return;
                }
            }
            Customer existing = customerDao.findByEmail(cleanEmail);
            if (existing != null && !existing.getCustomerId().equals(cust.getCustomerId())) {
                JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                        "An account with this email already exists.");
                return;
            }
            cust.setEmail(cleanEmail);
        }

        if (name != null) cust.setName(name.trim());
        if (identityCard != null && !identityCard.trim().isEmpty()) {
            String cleanId = identityCard.trim();
            if (!cleanId.equals(cust.getIdentityCard())) {
                Customer existingId = customerDao.findByIdentityCard(cleanId);
                if (existingId != null && !existingId.getCustomerId().equals(cust.getCustomerId())) {
                    JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                            "An account with this Citizen ID / Passport already exists.");
                    return;
                }
            }
            cust.setIdentityCard(cleanId);
        } else if (identityCard != null) {
            cust.setIdentityCard(null);
        }
        if (address != null) cust.setAddress(address.trim());

        try {
            customerDao.edit(cust);
            JsonResponse.ok(response, "message", "Profile updated successfully.",
                    "customer", customerPayload(cust));
        } catch (Exception ex) {
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to update profile: " + ex.getMessage());
        }
    }

    private void handleSendChangeEmailOtp(HttpServletRequest request, HttpServletResponse response, Customer cust)
            throws IOException {
        if (RateLimiter.getInstance().isRateLimited(getClientIp(request), null)) {
            JsonResponse.errorKey(response, 429, "RATE_LIMIT_EXCEEDED",
                    "Too many attempts. Please wait 10 minutes.");
            return;
        }
        String rawBody = readBody(request);
        JsonObject json = parseJsonObject(rawBody);
        Map<String, String> form = parseFormBody(rawBody);

        String newEmail = extractParam(request, json, form, "email");
        if (newEmail == null || newEmail.trim().isEmpty()) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "New email address is required.");
            return;
        }
        newEmail = newEmail.trim().toLowerCase(Locale.ROOT);

        if (newEmail.equals(cust.getEmail().trim().toLowerCase(Locale.ROOT))) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Please enter a different email address.");
            return;
        }
        if (customerDao.findByEmail(newEmail) != null) {
            JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                    "An account with this email already exists.");
            return;
        }

        String otp = String.valueOf(100000 + OTP_RANDOM.nextInt(900000));
        log("Email change OTP issued for customer " + cust.getEmail() + " to new email " + newEmail);

        if (!GmailNotifier.sendCustomerEmailChangeOtp(newEmail, cust.getName(), otp)) {
            JsonResponse.error(response, HttpServletResponse.SC_OK,
                    "Verification email could not be sent. Check SMTP settings.");
            return;
        }

        OtpStore.store("change-email:" + cust.getEmail().trim().toLowerCase(Locale.ROOT) + ":" + newEmail, otp, 300);
        JsonResponse.ok(response, "message", "Verification code sent to your new email.", "email", newEmail);
    }

    private void handleChangePassword(HttpServletRequest request, HttpServletResponse response, Customer cust)
            throws IOException {
        String rawBody = readBody(request);
        JsonObject json = parseJsonObject(rawBody);
        Map<String, String> form = parseFormBody(rawBody);

        String oldPassword = extractParam(request, json, form, "oldPassword");
        String newPassword = extractParam(request, json, form, "newPassword");
        String confirmPassword = extractParam(request, json, form, "confirmPassword");

        if (HelperUtils.blank(oldPassword) || HelperUtils.blank(newPassword) || HelperUtils.blank(confirmPassword)) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "All password fields are required.");
            return;
        }
        if (!newPassword.equals(confirmPassword)) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "New password and confirmation do not match.");
            return;
        }
        if (newPassword.trim().length() < 6) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "New password must be at least 6 characters.");
            return;
        }
        String storedHash = cust.getPasswordHash();
        if (storedHash == null || !PasswordUtils.verify(oldPassword.trim(), storedHash.trim())) {
            JsonResponse.error(response, HttpServletResponse.SC_UNAUTHORIZED, "Current password is incorrect.");
            return;
        }

        try {
            cust.setPasswordHash(PasswordUtils.hash(newPassword.trim()));
            customerDao.edit(cust);
            JsonResponse.ok(response, "message", "Password changed successfully.");
        } catch (Exception ex) {
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to change password: " + ex.getMessage());
        }
    }

    // ── Bookings, Tracking & Ticket QR ───────────────────────────────────────

    private void handleCustomerBookings(HttpServletResponse response, Customer customer) throws IOException {
        try {
            List<Booking> bookings = bookingDao.findBookingsForCustomerAccount(
                    customer.getCustomerId(), customer.getEmail());
            JsonResponse.ok(response, "bookings",
                    JsonResponse.mapList(bookings, this::customerBookingPayload));
        } catch (Exception exception) {
            log("Unable to load customer bookings", exception);
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to load your bookings.");
        }
    }

    private void handleAccountTrack(HttpServletResponse response, Customer customer, String query)
            throws IOException {
        try {
            Integer customerId = customer.getCustomerId();
            List<Booking> accountBookings = bookingDao.findBookingsForCustomerAccount(
                    customerId, customer.getEmail());
            boolean contactMatch = !HelperUtils.blank(query)
                    && customer.getEmail() != null
                    && query.trim().equalsIgnoreCase(customer.getEmail().trim());
            String queryPlate = InputValidator.normalizePlate(query);
            boolean plateMatch = !queryPlate.isEmpty()
                    && (hasBookingPlate(accountBookings, queryPlate)
                    || hasRegisteredPlate(customerId, queryPlate)
                    || hasMonthlyPassPlate(customerId, queryPlate));

            if (!contactMatch && !plateMatch) {
                JsonResponse.error(response, HttpServletResponse.SC_FORBIDDEN,
                        "This search value does not belong to the signed-in account.");
                return;
            }

            List<Booking> visibleBookings = accountBookings;
            if (!contactMatch) {
                visibleBookings = new ArrayList<>();
                for (Booking b : accountBookings) {
                    if (queryPlate.equals(InputValidator.normalizePlate(b.getLicensePlate()))) {
                        visibleBookings.add(b);
                    }
                }
            }
            JsonResponse.ok(response,
                    "verification", "account",
                    "bookings", JsonResponse.mapList(visibleBookings,
                            b -> BookingBaseServlet.serializeTrackingBooking(bookingDao, b)));
        } catch (Exception exception) {
            log("Unable to track authenticated customer bookings", exception);
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to track bookings.");
        }
    }

    private void handleBookingQr(HttpServletResponse response, Customer customer, Integer bookingId)
            throws IOException {
        if (bookingId == null) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid booking ID.");
            return;
        }
        Booking booking = bookingDao.findBookingDetails(bookingId);
        if (booking == null
                || booking.getCustomer() == null
                || !customer.getCustomerId().equals(booking.getCustomer().getCustomerId())) {
            JsonResponse.error(response, HttpServletResponse.SC_FORBIDDEN,
                    "This booking does not belong to your account.");
            return;
        }
        TicketJpaController.TicketQrDetails details = ticketDao.getAccountTicketQr(bookingId);
        if (details == null) {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Ticket not found.");
            return;
        }
        JsonResponse.ok(response,
                "ticketId", details.getTicketId(), "bookingId", details.getBookingId(),
                "qrText", JsonResponse.str(details.getQrText()), "ticketCode", JsonResponse.str(details.getTicketCode()),
                "slot", JsonResponse.str(details.getSlot()), "areaCode", JsonResponse.str(details.getAreaCode()),
                "floorName", JsonResponse.str(details.getFloorName()), "buildingName", JsonResponse.str(details.getBuildingName()),
                "customerName", JsonResponse.str(details.getCustomerName()), "licensePlate", JsonResponse.str(details.getLicensePlate()),
                "targetTime", JsonResponse.str(details.getTargetTime()), "departureTime", JsonResponse.str(details.getDepartureTime()),
                "status", JsonResponse.str(details.getStatus()));
    }

    private void handleCancelOwnedBooking(HttpServletResponse response, Customer customer, Integer bookingId)
            throws IOException {
        if (bookingId == null) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid booking ID.");
            return;
        }
        try {
            Booking booking = bookingDao.findBookingDetails(bookingId);
            if (booking == null) {
                JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Booking not found.");
                return;
            }
            boolean ownerMatch = (booking.getCustomer() != null
                    && customer.getCustomerId().equals(booking.getCustomer().getCustomerId()))
                    || (booking.getCustomerEmail() != null && customer.getEmail() != null
                    && booking.getCustomerEmail().trim().equalsIgnoreCase(customer.getEmail().trim()));
            if (!ownerMatch) {
                JsonResponse.error(response, HttpServletResponse.SC_FORBIDDEN,
                        "This booking does not belong to your account.");
                return;
            }
            BookingBaseServlet.executeCustomerCancellation(bookingDao, booking, response);
        } catch (Exception ex) {
            log("Unable to cancel owned booking", ex);
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to cancel booking.");
        }
    }

    // ── Vehicles ─────────────────────────────────────────────────────────────

    private void handleCustomerVehicles(HttpServletResponse response, Customer customer) throws IOException {
        try {
            List<Vehicle> vehicles = vehicleDao.findByCustomerId(customer.getCustomerId());
            List<Object> items = JsonResponse.mapList(vehicles, v -> JsonResponse.obj(
                    "vehicleId", v.getVehicleId(),
                    "licensePlate", JsonResponse.str(v.getLicensePlate()),
                    "vehicleTypeId", v.getVehicleTypeId().getVehicleTypeId(),
                    "vehicleTypeName", JsonResponse.str(v.getVehicleTypeId().getTypeName()),
                    "model", JsonResponse.str(v.getModel()),
                    "color", JsonResponse.str(v.getColor()),
                    "registrationCard", JsonResponse.str(v.getRegistrationCard()),
                    "createdAt", JsonResponse.fmtDate(v.getCreatedAt(), "yyyy-MM-dd'T'HH:mm:ss"),
                    "approved", VehicleService.getInstance().isPlateApproved(v.getLicensePlate())));
            JsonResponse.ok(response, "vehicles", items);
        } catch (Exception exception) {
            log("Unable to load customer vehicles", exception);
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to load registered vehicles.");
        }
    }

    private void handleRegisterVehicle(HttpServletRequest request, HttpServletResponse response, Customer owner)
            throws IOException {
        Integer customerId = owner.getCustomerId();
        String rawBody = readBody(request);
        JsonObject json = parseJsonObject(rawBody);
        Map<String, String> form = parseFormBody(rawBody);

        String licensePlate = extractParam(request, json, form, "licensePlate");
        String vehicleTypeIdStr = extractParam(request, json, form, "vehicleTypeId");
        String model = extractParam(request, json, form, "model");
        String color = extractParam(request, json, form, "color");
        String tempDocId = extractParam(request, json, form, "tempDocId");

        if (HelperUtils.blank(licensePlate) || HelperUtils.blank(vehicleTypeIdStr)) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Missing required plate or vehicle type parameter.");
            return;
        }

        BlacklistRecord financialRestriction = blacklistDao.findFinancialMatch(owner.getEmail(), licensePlate);
        if (financialRestriction != null) {
            JsonResponse.status(response, HttpServletResponse.SC_FORBIDDEN, false,
                    "errorCode", "OUTSTANDING_PARKING_FEE",
                    "message", "You have an outstanding unpaid parking fee — please settle it to continue booking.",
                    "debtId", financialRestriction.getSourceDebtId());
            return;
        }

        String upperPlate = licensePlate.trim().toUpperCase(Locale.ROOT);
        boolean isTempPlate = upperPlate.startsWith("T");
        String normalizedPlate = InputValidator.normalizePlate(licensePlate);
        for (Vehicle v : vehicleDao.findByCustomerId(customerId)) {
            if (InputValidator.normalizePlate(v.getLicensePlate()).equals(normalizedPlate)) {
                JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                        "This vehicle is already registered under your account.");
                return;
            }
        }

        boolean isConflict = isPlateOwnedByAnotherCustomer(normalizedPlate, customerId);

        String contentType = request.getContentType();
        boolean isMultipart = contentType != null && contentType.toLowerCase(Locale.ROOT).startsWith("multipart/");
        Part regCardPart = null;
        if (isMultipart) {
            try {
                regCardPart = request.getPart("registrationCardFile");
            } catch (Exception ignored) {}
        }
        if (regCardPart == null || regCardPart.getSize() == 0) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Vehicle registration card file is required.");
            return;
        }

        String regCardPath;
        try {
            regCardPath = saveUploadedVehicleDoc(request, regCardPart,
                    "/uploads/registration_cards/" + customerId, "reg_card_");
        } catch (Exception e) {
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to upload registration card: " + e.getMessage());
            return;
        }
        if (regCardPath == null) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Invalid registration card file format. Only images and videos are allowed.");
            return;
        }

        String fileRelativePath = null;
        if (isTempPlate || isConflict) {
            Part filePart = null;
            try {
                filePart = request.getPart("tempDocFile");
            } catch (Exception ignored) {}
            if (filePart == null || filePart.getSize() == 0) {
                if (isConflict) {
                    JsonResponse.errorCode(response, HttpServletResponse.SC_BAD_REQUEST,
                            "OWNERSHIP_CONFLICT_PROOF_REQUIRED",
                            "This license plate is registered to another account. You must upload proof of new ownership (Sales Contract or Transfer Document) to proceed.");
                } else {
                    JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                            "An attachment of your temporary registration document is required.");
                }
                return;
            }
            try {
                fileRelativePath = saveUploadedVehicleDoc(request, filePart,
                        "/uploads/plate_approval/" + customerId, isConflict ? "transfer_" : "temp_");
            } catch (Exception e) {
                JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                        "Failed to upload document image: " + e.getMessage());
                return;
            }
            if (fileRelativePath == null) {
                JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                        "Invalid file format. Only images and videos are allowed.");
                return;
            }
        }

        String docInfo = tempDocId != null ? tempDocId.trim() : "";
        if (fileRelativePath != null) {
            docInfo = docInfo.isEmpty()
                    ? "[File: " + fileRelativePath + "]"
                    : docInfo + " [File: " + fileRelativePath + "]";
        }

        try {
            int vehicleTypeId = Integer.parseInt(vehicleTypeIdStr.trim());
            Vehicle vehicle = VehicleService.getInstance().resolveVehicle(licensePlate, vehicleTypeId, owner, docInfo);
            EntityManager em = vehicleDao.getEntityManager();
            EntityTransaction tx = em.getTransaction();
            try {
                tx.begin();
                Vehicle mergedVehicle = em.find(Vehicle.class, vehicle.getVehicleId());
                if (model != null) mergedVehicle.setModel(model.trim());
                if (color != null) mergedVehicle.setColor(color.trim());
                mergedVehicle.setRegistrationCard(regCardPath);
                em.merge(mergedVehicle);

                boolean approved = !isConflict && VehicleService.getInstance().isPlateApproved(licensePlate);
                if (approved) {
                    String cleanPlate = licensePlate.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
                    em.createNativeQuery(
                            "UPDATE monthly_pass mp SET status = 'ACTIVE' FROM vehicle v "
                            + "WHERE mp.vehicle_id = v.vehicle_id "
                            + "AND UPPER(REPLACE(REPLACE(REPLACE(BTRIM(v.license_plate), '-', ''), ' ', ''), '.', '')) = ?1 "
                            + "AND mp.status = 'PENDING_APPROVAL'")
                            .setParameter(1, cleanPlate)
                            .executeUpdate();
                }
                tx.commit();
            } catch (Exception e) {
                if (tx.isActive()) tx.rollback();
                log("Error updating newly registered vehicle metadata", e);
            } finally {
                em.close();
            }

            boolean approved = !isConflict && VehicleService.getInstance().isPlateApproved(licensePlate);
            JsonResponse.ok(response, "message", "Vehicle registered successfully.", "approved", approved);
        } catch (VehicleService.VehicleException ex) {
            JsonResponse.errorCode(response, HttpServletResponse.SC_BAD_REQUEST,
                    ex.getCode().toUpperCase(Locale.ROOT), ex.getMessage());
        } catch (Exception ex) {
            log("Unable to register vehicle", ex);
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Failed to register vehicle.");
        }
    }

    private void handleUpdateVehicle(HttpServletRequest request, HttpServletResponse response, Customer owner)
            throws IOException {
        Integer customerId = owner.getCustomerId();
        String rawBody = readBody(request);
        JsonObject json = parseJsonObject(rawBody);
        Map<String, String> form = parseFormBody(rawBody);

        String[] segs = pathSegments(request);
        Integer vehicleId = segs.length == 1
                ? parsePositiveInt(segs[0])
                : parsePositiveInt(extractParam(request, json, form, "vehicleId"));
        if (vehicleId == null) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Missing or invalid vehicleId.");
            return;
        }

        String licensePlate = extractParam(request, json, form, "licensePlate");
        String model = extractParam(request, json, form, "model");
        String color = extractParam(request, json, form, "color");

        try {
            Vehicle vehicle = vehicleDao.findVehicle(vehicleId);
            if (vehicle == null) {
                JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Vehicle not found.");
                return;
            }
            if (vehicle.getCustomerId() == null || !vehicle.getCustomerId().getCustomerId().equals(customerId)) {
                JsonResponse.error(response, HttpServletResponse.SC_FORBIDDEN, "You do not own this vehicle.");
                return;
            }

            boolean plateChanged = licensePlate != null && !licensePlate.trim().isEmpty()
                    && !InputValidator.normalizePlate(vehicle.getLicensePlate())
                            .equals(InputValidator.normalizePlate(licensePlate));

            EntityManager em = vehicleDao.getEntityManager();
            EntityTransaction tx = em.getTransaction();
            try {
                tx.begin();
                Vehicle mergedVehicle = em.find(Vehicle.class, vehicleId);

                if (plateChanged) {
                    String normalizedNewPlate = InputValidator.normalizePlate(licensePlate);
                    for (Vehicle v : vehicleDao.findByCustomerId(customerId)) {
                        if (!v.getVehicleId().equals(vehicleId)
                                && InputValidator.normalizePlate(v.getLicensePlate()).equals(normalizedNewPlate)) {
                            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                                    "This vehicle is already registered under your account.");
                            tx.rollback();
                            return;
                        }
                    }

                    cancelActivePassesAndBookingsForPlate(em, customerId, mergedVehicle.getLicensePlate(),
                            "Vehicle unlinked/deleted from customer account during plate edit");

                    VehicleOwnershipHistory history = new VehicleOwnershipHistory();
                    history.setVehicle(mergedVehicle);
                    history.setOldCustomer(owner);
                    history.setNewCustomer(null);
                    history.setChangedAt(new Date());
                    history.setNotes("Removed vehicle from registered list during plate edit");
                    em.persist(history);

                    mergedVehicle.setCustomerId(null);
                    em.merge(mergedVehicle);

                    int vehicleTypeId = vehicle.getVehicleTypeId().getVehicleTypeId();
                    Vehicle resolvedVehicle = VehicleService.getInstance()
                            .resolveVehicle(em, licensePlate, vehicleTypeId, owner, null);
                    Vehicle mergedNewVehicle = em.find(Vehicle.class, resolvedVehicle.getVehicleId());
                    if (model != null) mergedNewVehicle.setModel(model.trim());
                    if (color != null) mergedNewVehicle.setColor(color.trim());
                    em.merge(mergedNewVehicle);

                    if (VehicleService.getInstance().isPlateApproved(licensePlate)) {
                        String cleanPlate = licensePlate.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
                        em.createNativeQuery(
                                "UPDATE monthly_pass mp SET status = 'ACTIVE' FROM vehicle v "
                                + "WHERE mp.vehicle_id = v.vehicle_id "
                                + "AND UPPER(REPLACE(REPLACE(REPLACE(BTRIM(v.license_plate), '-', ''), ' ', ''), '.', '')) = ?1 "
                                + "AND mp.status = 'PENDING_APPROVAL'")
                                .setParameter(1, cleanPlate)
                                .executeUpdate();
                    }
                } else {
                    if (model != null) mergedVehicle.setModel(model.trim());
                    if (color != null) mergedVehicle.setColor(color.trim());
                    em.merge(mergedVehicle);
                }

                String plateToCheck = (licensePlate != null && !licensePlate.trim().isEmpty())
                        ? licensePlate : mergedVehicle.getLicensePlate();
                boolean approved = VehicleService.getInstance().isPlateApproved(plateToCheck);
                tx.commit();
                JsonResponse.ok(response, "message", "Vehicle details updated successfully.", "approved", approved);
            } catch (VehicleService.VehicleException ex) {
                if (tx.isActive()) tx.rollback();
                JsonResponse.errorCode(response, HttpServletResponse.SC_BAD_REQUEST,
                        ex.getCode().toUpperCase(Locale.ROOT), ex.getMessage());
            } catch (Exception ex) {
                if (tx.isActive()) tx.rollback();
                throw ex;
            } finally {
                em.close();
            }
        } catch (Exception ex) {
            log("Unable to update vehicle details", ex);
            Throwable t = ex;
            while (t.getCause() != null) t = t.getCause();
            String msg = t.getMessage();
            if (msg != null && (msg.contains("UQ_Vehicle_Plate") || msg.contains("duplicate key"))) {
                JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                        "This vehicle plate is already registered to another owner.");
            } else {
                JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                        "Failed to update vehicle details: " + ex.getMessage());
            }
        }
    }

    private void handleDeleteVehicle(HttpServletRequest request, HttpServletResponse response, Customer owner)
            throws IOException {
        Integer customerId = owner.getCustomerId();
        String[] segs = pathSegments(request);
        Integer vehicleId = segs.length == 1
                ? parsePositiveInt(segs[0])
                : parsePositiveInt(request.getParameter("vehicleId"));
        if (vehicleId == null) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Missing or invalid vehicleId parameter.");
            return;
        }

        try {
            Vehicle vehicle = vehicleDao.findVehicle(vehicleId);
            if (vehicle == null) {
                JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Vehicle not found.");
                return;
            }
            if (vehicle.getCustomerId() == null || !vehicle.getCustomerId().getCustomerId().equals(customerId)) {
                JsonResponse.error(response, HttpServletResponse.SC_FORBIDDEN, "You do not own this vehicle.");
                return;
            }

            String checkPlate = InputValidator.normalizePlate(vehicle.getLicensePlate());
            EntityManager checkEm = vehicleDao.getEntityManager();
            try {
                List<?> activeSessions = checkEm.createNativeQuery(
                        "SELECT 1 FROM ticket t JOIN vehicle v ON v.vehicle_id = t.vehicle_id "
                        + "WHERE UPPER(REPLACE(REPLACE(REPLACE(BTRIM(v.license_plate), '-', ''), ' ', ''), '.', '')) = ?1 "
                        + "AND UPPER(BTRIM(t.status)) IN ('ACTIVE', 'CHECKED_IN')")
                        .setParameter(1, checkPlate)
                        .setMaxResults(1)
                        .getResultList();
                if (!activeSessions.isEmpty()) {
                    JsonResponse.error(response, HttpServletResponse.SC_CONFLICT,
                            "Cannot remove vehicle while an active parking session is in progress.");
                    return;
                }
            } finally {
                checkEm.close();
            }

            EntityManager em = vehicleDao.getEntityManager();
            EntityTransaction tx = em.getTransaction();
            try {
                tx.begin();
                Vehicle mergedVehicle = em.find(Vehicle.class, vehicleId);

                VehicleOwnershipHistory history = new VehicleOwnershipHistory();
                history.setVehicle(mergedVehicle);
                history.setOldCustomer(owner);
                history.setNewCustomer(null);
                history.setChangedAt(new Date());
                history.setNotes("Removed vehicle from registered list in customer dashboard");
                em.persist(history);

                cancelActivePassesAndBookingsForPlate(em, customerId, mergedVehicle.getLicensePlate(),
                        "Vehicle unlinked/deleted from customer account");

                mergedVehicle.setCustomerId(null);
                em.merge(mergedVehicle);

                tx.commit();
                JsonResponse.ok(response, "message", "Vehicle successfully removed.");
            } catch (Exception ex) {
                if (tx.isActive()) tx.rollback();
                throw ex;
            } finally {
                em.close();
            }
        } catch (Exception ex) {
            log("Unable to delete/unlink vehicle", ex);
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Failed to remove vehicle.");
        }
    }

    private void handleVehicleAlerts(HttpServletResponse response, Customer customer) throws IOException {
        Integer customerId = customer.getCustomerId();
        EntityManager em = customerDao.getEntityManager();
        try {
            List<OperationalException> allPlateOrDisputes = em.createQuery(
                    "SELECT r FROM OperationalException r WHERE r.exceptionType IN ('PLATE_APPROVAL', 'OWNERSHIP_CONFLICT') ORDER BY r.createdAt DESC",
                    OperationalException.class)
                    .getResultList();
            List<OperationalException> list = new ArrayList<>();
            for (OperationalException r : allPlateOrDisputes) {
                if (customer.getEmail() != null && customer.getEmail().equalsIgnoreCase(r.getCustomerEmail())) {
                    list.add(r);
                }
            }

            List<Vehicle> myVehicles = em.createQuery(
                    "SELECT v FROM Vehicle v WHERE v.customerId.customerId = :cId", Vehicle.class)
                    .setParameter("cId", customerId)
                    .getResultList();
            List<OperationalException> originalOwnerDisputes = new ArrayList<>();
            if (!myVehicles.isEmpty()) {
                List<String> myNormalizedPlates = new ArrayList<>();
                for (Vehicle v : myVehicles) {
                    myNormalizedPlates.add(InputValidator.normalizePlate(v.getLicensePlate()));
                }
                List<OperationalException> allPendingDisputes = em.createQuery(
                        "SELECT r FROM OperationalException r WHERE r.exceptionType = 'OWNERSHIP_CONFLICT' AND UPPER(r.status) = 'PENDING_REVIEW'",
                        OperationalException.class)
                        .getResultList();
                for (OperationalException r : allPendingDisputes) {
                    if (r.getLicensePlate() != null
                            && myNormalizedPlates.contains(InputValidator.normalizePlate(r.getLicensePlate()))) {
                        originalOwnerDisputes.add(r);
                    }
                }
            }

            List<Map<String, Object>> notifications = new ArrayList<>();
            for (OperationalException ex : list) {
                String type = "warning";
                boolean isDispute = "OWNERSHIP_CONFLICT".equals(ex.getExceptionType());
                String title = isDispute ? "Vehicle Dispute Pending" : "Special Plate Pending";
                String message = isDispute
                        ? "Your ownership dispute for license plate " + ex.getLicensePlate() + " is waiting for Manager approval."
                        : "Your special temporary license plate " + ex.getLicensePlate() + " is waiting for Manager approval.";
                String status = ex.getStatus() != null ? ex.getStatus().trim().toLowerCase(Locale.ROOT) : "";
                if ("resolved".equals(status) || "approved".equals(status)) {
                    type = "success";
                    title = isDispute ? "Vehicle Dispute Approved" : "Special Plate Approved";
                    message = isDispute
                            ? "Your ownership dispute for license plate " + ex.getLicensePlate() + " has been approved by the Manager."
                            : "Your special temporary license plate " + ex.getLicensePlate() + " has been approved by the Manager.";
                } else if ("rejected".equals(status)) {
                    type = "danger";
                    title = isDispute ? "Vehicle Dispute Rejected" : "Special Plate Rejected";
                    message = isDispute
                            ? "Your ownership dispute for license plate " + ex.getLicensePlate() + " was rejected by the Manager."
                            : "Your special temporary license plate " + ex.getLicensePlate() + " was rejected by the Manager.";
                    if (ex.getStaffNote() != null && !ex.getStaffNote().trim().isEmpty()) {
                        message += " Reason: " + ex.getStaffNote().trim();
                    }
                }
                notifications.add(JsonResponse.obj(
                        "id", "plate-approval-" + ex.getExceptionId(),
                        "type", type, "title", JsonResponse.str(title),
                        "message", JsonResponse.str(message),
                        "licensePlate", JsonResponse.str(ex.getLicensePlate()),
                        "status", JsonResponse.str(status),
                        "isOriginalOwnerNotice", false));
            }

            for (OperationalException ex : originalOwnerDisputes) {
                String message = "Another customer has filed an ownership dispute for your vehicle with license plate "
                        + ex.getLicensePlate() + ". An administrator is reviewing this request.";
                notifications.add(JsonResponse.obj(
                        "id", "original-owner-dispute-" + ex.getExceptionId(),
                        "type", "danger", "title", "License Plate Dispute Notice",
                        "message", message,
                        "licensePlate", JsonResponse.str(ex.getLicensePlate()),
                        "status", "pending_review",
                        "isOriginalOwnerNotice", true));
            }
            JsonResponse.ok(response, "notifications", notifications);
        } catch (Exception exception) {
            log("Unable to load customer notifications", exception);
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to load notifications.");
        } finally {
            em.close();
        }
    }

    // ── Shared helpers ───────────────────────────────────────────────────────

    private void cancelActivePassesAndBookingsForPlate(EntityManager em, Integer customerId,
            String oldPlate, String reason) {
        String normalizedOldPlate = InputValidator.normalizePlate(oldPlate);
        List<MonthlyPass> customerPasses = em.createQuery(
                "SELECT m FROM MonthlyPass m JOIN FETCH m.vehicle WHERE m.customer.customerId = :cId AND m.status IN ('ACTIVE', 'PENDING_PAYMENT', 'SUSPENDED', 'PENDING_APPROVAL')",
                MonthlyPass.class)
                .setParameter("cId", customerId)
                .getResultList();
        for (MonthlyPass pass : customerPasses) {
            if (InputValidator.normalizePlate(pass.getLicensePlate()).equals(normalizedOldPlate)) {
                pass.setStatus("CANCELLED");
                pass.setDeactivationReason("Vehicle unlinked/deleted from customer account");
                em.merge(pass);
            }
        }

        List<Booking> customerBookings = em.createQuery(
                "SELECT b FROM Booking b JOIN FETCH b.vehicle WHERE b.customer.customerId = :cId AND UPPER(b.status) IN ('ACTIVE', 'PENDING_PAYMENT', 'PENDING_APPROVAL', 'NEEDS_REVIEW')",
                Booking.class)
                .setParameter("cId", customerId)
                .getResultList();
        for (Booking booking : customerBookings) {
            if (InputValidator.normalizePlate(booking.getLicensePlate()).equals(normalizedOldPlate)) {
                booking.setStatus("CANCELLED");
                booking.setCancellationReason(reason);
                em.createQuery(constants.SQLCommands.CANCEL_UNUSED_TICKETS_FOR_BOOKING)
                        .setParameter("bookingId", booking.getBookingId())
                        .executeUpdate();
                em.merge(booking);
            }
        }
    }

    private boolean isPlateOwnedByAnotherCustomer(String normalizedPlate, Integer customerId) {
        EntityManager em = vehicleDao.getEntityManager();
        try {
            List<Vehicle> existingList = em.createNativeQuery(
                    "SELECT * FROM vehicle WHERE UPPER(REPLACE(REPLACE(REPLACE(BTRIM(license_plate), '-', ''), ' ', ''), '.', '')) = ?1",
                    Vehicle.class)
                    .setParameter(1, normalizedPlate)
                    .getResultList();
            if (!existingList.isEmpty()) {
                Vehicle v = existingList.get(0);
                return v.getCustomerId() != null && !v.getCustomerId().getCustomerId().equals(customerId);
            }
            return false;
        } catch (Exception ignored) {
            return false;
        } finally {
            em.close();
        }
    }

    private String saveUploadedVehicleDoc(HttpServletRequest request, Part part,
            String relativeDir, String filenamePrefix) throws IOException {
        String submittedFileName = extractSubmittedFileName(part);
        if (submittedFileName == null || submittedFileName.isEmpty()) {
            return null;
        }
        String mimeType = part.getContentType();
        if (mimeType == null || (!mimeType.startsWith("image/") && !mimeType.startsWith("video/")
                && !mimeType.equalsIgnoreCase("application/pdf"))) {
            return null;
        }
        String uploadRoot = request.getServletContext().getRealPath(relativeDir);
        File dir = new File(uploadRoot);
        if (!dir.exists()) {
            dir.mkdirs();
        }
        String ext = "";
        int dotIdx = submittedFileName.lastIndexOf('.');
        if (dotIdx >= 0) {
            ext = submittedFileName.substring(dotIdx);
        }
        String uniqueName = filenamePrefix + UUID.randomUUID().toString() + ext;
        Path destPath = new File(dir, uniqueName).toPath();
        Files.copy(part.getInputStream(), destPath, StandardCopyOption.REPLACE_EXISTING);
        return relativeDir + "/" + uniqueName;
    }

    private String extractSubmittedFileName(Part part) {
        String disposition = part.getHeader("content-disposition");
        if (disposition == null) return null;
        for (String token : disposition.split(";")) {
            token = token.trim();
            if (token.startsWith("filename")) {
                String name = token.substring(token.indexOf('=') + 1).trim();
                return name.replaceAll("^\"|\"$", "");
            }
        }
        return null;
    }

    private Map<String, Object> customerPayload(Customer cust) {
        return JsonResponse.obj(
                "customerId", cust.getCustomerId(),
                "name", JsonResponse.str(cust.getName()),
                "email", JsonResponse.str(cust.getEmail()),
                "identityCard", JsonResponse.str(cust.getIdentityCard()),
                "address", JsonResponse.str(cust.getAddress()),
                "status", JsonResponse.str(cust.getStatus()));
    }

    private Map<String, Object> customerBookingPayload(Booking booking) {
        return JsonResponse.obj(
                "bookingId", booking.getBookingId(),
                "slotCode", JsonResponse.str(booking.getSlotId() == null ? "" : booking.getSlotId().getSlotCode()),
                "areaCode", JsonResponse.str(slotAreaCode(booking)),
                "floorName", JsonResponse.str(slotFloorName(booking)),
                "buildingName", JsonResponse.str(slotBuildingName(booking)),
                "vehicleTypeName", JsonResponse.str(
                        booking.getVehicleTypeId() == null ? "" : booking.getVehicleTypeId().getTypeName()),
                "licensePlate", JsonResponse.str(booking.getLicensePlate()),
                "targetTime", JsonResponse.fmtDate(booking.getTargetTime(), "yyyy-MM-dd'T'HH:mm:ss"),
                "departureTime", JsonResponse.fmtDate(booking.getDepartureTime(), "yyyy-MM-dd'T'HH:mm:ss"),
                "createdAt", JsonResponse.fmtDate(booking.getCreatedAt(), "yyyy-MM-dd'T'HH:mm:ss"),
                "status", JsonResponse.str(booking.getStatus()),
                "bookingType", JsonResponse.str(resolveBookingType(booking)),
                "sourceType", JsonResponse.str(booking.getSourceType() != null ? booking.getSourceType() : "ONLINE"),
                "paymentMethod", JsonResponse.str(booking.getPaymentMethod()));
    }

    private String resolveBookingType(Booking booking) {
        String source = booking.getSourceType();
        if (source != null && !source.trim().isEmpty()) {
            String clean = source.trim().toUpperCase(Locale.ROOT);
            if ("MONTHLY_PASS".equals(clean) || "ACCOUNT_LINKED".equals(clean)
                    || "WALK_IN".equals(clean) || "GUEST".equals(clean)) {
                return clean;
            }
            if ("STAFF".equals(clean) || "WALKIN".equals(clean)) return "WALK_IN";
        }
        if (booking.getCustomer() != null) return "ACCOUNT_LINKED";
        if (booking.getCreatedByStaff() != null) return "WALK_IN";
        return "GUEST";
    }

    private String slotAreaCode(Booking booking) {
        try {
            Parkingslot slot = booking.getSlotId();
            return (slot == null || slot.getAreaId() == null) ? "" : slot.getAreaId().getAreaCode();
        } catch (Exception ignored) {
            return "";
        }
    }

    private String slotFloorName(Booking booking) {
        try {
            Parkingslot slot = booking.getSlotId();
            if (slot == null || slot.getAreaId() == null) return "";
            Floor floor = slot.getAreaId().getFloorId();
            if (floor == null) return "";
            String name = floor.getName();
            return (name != null && !name.trim().isEmpty()) ? name
                    : (floor.getFloorCode() == null ? "" : floor.getFloorCode());
        } catch (Exception ignored) {
            return "";
        }
    }

    private String slotBuildingName(Booking booking) {
        try {
            Parkingslot slot = booking.getSlotId();
            if (slot == null || slot.getAreaId() == null) return "";
            Floor floor = slot.getAreaId().getFloorId();
            if (floor == null) return "";
            Building building = floor.getBuildingId();
            return building == null ? "" : building.getName();
        } catch (Exception ignored) {
            return "";
        }
    }

    private boolean hasBookingPlate(List<Booking> bookings, String normalizedPlate) {
        for (Booking b : bookings) {
            if (normalizedPlate.equals(InputValidator.normalizePlate(b.getLicensePlate()))) return true;
        }
        return false;
    }

    private boolean hasRegisteredPlate(Integer customerId, String normalizedPlate) {
        for (Vehicle v : vehicleDao.findByCustomerId(customerId)) {
            if (normalizedPlate.equals(InputValidator.normalizePlate(v.getLicensePlate()))) return true;
        }
        return false;
    }

    private boolean hasMonthlyPassPlate(Integer customerId, String normalizedPlate) {
        for (MonthlyPass pass : monthlyPassDao.findByCustomerId(customerId)) {
            if (normalizedPlate.equals(InputValidator.normalizePlate(pass.getLicensePlate()))) return true;
        }
        return false;
    }

    private String getClientIp(HttpServletRequest request) {
        String xf = request.getHeader("X-Forwarded-For");
        if (xf != null && !xf.isEmpty()) {
            return xf.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
