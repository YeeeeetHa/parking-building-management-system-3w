package controller;

import dao.BookingJpaController;
import dao.BlacklistJpaController;
import dao.TicketJpaController;
import dao.TicketJpaController.TicketView;
import dto.Booking;
import dto.Parkingslot;
import dto.Vehicletype;
import dto.Customer;
import dto.Vehicle;
import dao.CustomerJpaController;
import java.io.IOException;
import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import javax.persistence.EntityManager;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import utils.AuthUtils;
import utils.InputValidator;
import utils.JpaFactory;
import utils.SessionManager;

/**
 * Role-protected controller for staff-created advance bookings.
 */
@WebServlet(name = "StaffBookingController", urlPatterns = { "/api/v1/staff/bookings", "/api/v1/staff/bookings/slots" })
public class StaffBookingController extends HttpServlet {

    private final SessionManager sessions = new SessionManager(JpaFactory.getStaffController());
    private final BookingJpaController bookingDao = JpaFactory.getBookingController();
    private final BlacklistJpaController blacklistDao = JpaFactory.getBlacklistController();
    private final TicketJpaController ticketDao = JpaFactory.getTicketController();
    private final CustomerJpaController customerDao = JpaFactory.getCustomerController();

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization, Idempotency-Key");
        response.setStatus(HttpServletResponse.SC_OK);
    }

    private void prepareJson(HttpServletResponse response) {
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Access-Control-Allow-Origin", "*");
    }

    private void writeError(HttpServletResponse response, int status, String code, String message) throws IOException {
        response.setStatus(status);
        response.getWriter().write("{\"success\":false,\"errorCode\":\"" + code + "\",\"message\":\"" + escapeJson(message) + "\"}");
    }

    private AuthContext authenticate(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String token = AuthUtils.requireRole(request, response, sessions, "manager", "staff");
        if (token == null) {
            return null;
        }
        try {
            return new AuthContext(Integer.parseInt(sessions.getStaffIdByToken(token)));
        } catch (RuntimeException exception) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "UNAUTHORIZED", "Invalid staff session.");
            return null;
        }
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        AuthContext auth = authenticate(request, response);
        if (auth == null) {
            return;
        }

        String pathInfo = request.getPathInfo();
        // Since mapped to /bookings and /bookings/slots, check path
        if (request.getServletPath().endsWith("/slots")) {
            handleGetSlots(request, response);
        } else {
            writeError(response, HttpServletResponse.SC_METHOD_NOT_ALLOWED, "METHOD_NOT_ALLOWED", "Use GET /slots or POST /bookings.");
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        request.setCharacterEncoding("UTF-8");
        AuthContext auth = authenticate(request, response);
        if (auth == null) {
            return;
        }

        String customerName = trim(request.getParameter("customerName"));
        String customerPhone = trim(request.getParameter("customerPhone"));
        String customerEmail = trim(request.getParameter("customerEmail"));
        String licensePlate = trim(request.getParameter("licensePlate"));
        Integer vehicleType = parseInteger(request.getParameter("vehicleType"));
        Integer slotId = parseInteger(request.getParameter("slotId"));
        String paymentMethod = defaultValue(request.getParameter("paymentMethod"), "Cash");
        Date arrivalTime = parseDate(request.getParameter("arrivalTime"));
        Date departureTime = parseDate(request.getParameter("departureTime"));

        String idempotencyKey = request.getHeader("Idempotency-Key");
        if (blank(idempotencyKey)) {
            idempotencyKey = request.getParameter("idempotencyKey");
        }

        if (blank(customerName) || blank(customerPhone) || blank(customerEmail) || blank(licensePlate)
                || vehicleType == null || slotId == null || arrivalTime == null || departureTime == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "MISSING_FIELDS", "All fields are required.");
            return;
        }

        if (!InputValidator.isValidVietnameseName(customerName)) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "INVALID_NAME", "Customer Name contains invalid characters.");
            return;
        }

        if (!customerPhone.matches("^[0-9]{10}$")) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "INVALID_PHONE", "Enter a valid 10-digit phone number.");
            return;
        }

        if (!customerEmail.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "INVALID_EMAIL", "Enter a valid email address.");
            return;
        }

        Customer owner = customerDao.findByEmail(customerEmail);
        Vehicle vehicle = null;
        try {
            vehicle = service.VehicleService.getInstance().resolveVehicle(licensePlate, vehicleType, owner);
        } catch (service.VehicleService.VehicleException ex) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, ex.getCode().toUpperCase(), ex.getMessage());
            return;
        }

        boolean emailBlacklisted = blacklistDao.isEmailBlacklisted(customerEmail);
        boolean licensePlateBlacklisted = blacklistDao.isLicensePlateBlacklisted(licensePlate);
        if (emailBlacklisted || licensePlateBlacklisted) {
            String message = emailBlacklisted && licensePlateBlacklisted
                    ? "Mail and license plate are blacklisted"
                    : emailBlacklisted ? "Mail is blacklisted" : "License plate is blacklisted";
            writeError(response, HttpServletResponse.SC_FORBIDDEN, "BLACKLISTED_CUSTOMER", message);
            return;
        }

        if (!departureTime.after(arrivalTime)) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "INVALID_TIME", "Departure time must be after arrival time.");
            return;
        }

        EntityManager em = JpaFactory.getEntityManagerFactory().createEntityManager();
        try {
            // Check Idempotency Key
            if (!blank(idempotencyKey)) {
                Booking existing = findByIdempotencyKey(em, idempotencyKey.trim());
                if (existing != null) {
                    TicketView ticket = ticketDao.createTicketForPaidBooking(
                            existing.getBookingId(), existing.getPaymentMethod(), 0L); // fetch existing ticket
                    if (ticket != null) {
                        response.getWriter().write("{\"success\":true,\"replayed\":true,\"bookingId\":" + existing.getBookingId()
                                + ",\"ticketId\":" + ticket.getTicketId()
                                + ",\"qrText\":\"" + escapeJson(ticket.getQrText())
                                + "\",\"message\":\"Booking replayed successfully.\"}");
                        return;
                    }
                }
            }

            Booking booking = new Booking();
            booking.setCustomerName(customerName);
            booking.setCustomerPhone(customerPhone);
            booking.setCustomerEmail(customerEmail);
            booking.setLicensePlate(licensePlate);
            
            Vehicletype vt = em.find(Vehicletype.class, vehicleType);
            if (vt == null) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST, "INVALID_VEHICLE_TYPE", "Vehicle type not found.");
                return;
            }
            booking.setVehicleTypeId(vt);

            Parkingslot ps = em.find(Parkingslot.class, slotId);
            if (ps == null) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST, "INVALID_SLOT", "Parking slot not found.");
                return;
            }
            booking.setSlotId(ps);

            booking.setTargetTime(arrivalTime);
            booking.setDepartureTime(departureTime);
            booking.setPaymentMethod(paymentMethod);
            booking.setSourceType("WALK_IN");
            booking.setCreatedByStaffId(auth.staffId);
            booking.setIdempotencyKey(idempotencyKey);
            booking.setOverstayPenalty(BigDecimal.ZERO);
            booking.setCreatedAt(new Date());

            int bookingId = bookingDao.createAdvanceBooking(booking, null, null);
            if (bookingId == -6) {
                writeError(response, HttpServletResponse.SC_FORBIDDEN, "BLACKLISTED_CUSTOMER",
                        "This email address or license plate is on the blacklist and cannot be booked.");
                return;
            }
            if (bookingId == -2) {
                writeError(response, HttpServletResponse.SC_CONFLICT, "VEHICLE_TIME_CONFLICT", "This vehicle already has an active booking during that time.");
                return;
            }
            if (bookingId <= 0) {
                writeError(response, HttpServletResponse.SC_CONFLICT, "SLOT_CONFLICT", "That slot was just taken. Please select another slot.");
                return;
            }

            // Calculate Amount & Create Ticket
            long durationMillis = departureTime.getTime() - arrivalTime.getTime();
            long durationHours = (long) Math.ceil(durationMillis / (3600.0 * 1000.0));
            long amount = durationHours * vt.getPricePerHour().longValue();

            TicketView ticket = ticketDao.createTicketForBooking(bookingId, paymentMethod, amount, false);
            if (ticket == null) {
                writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "TICKET_ERROR", "Unable to issue ticket.");
                return;
            }

            // Record Audit Log Entry
            em.getTransaction().begin();
            em.createNativeQuery("INSERT INTO dbo.Audit_log (staff_id, action, target_type, target_id, detail, created_at) "
                    + "VALUES (?, 'STAFF_BOOKING_CREATED', 'Booking', ?, ?, SYSDATETIME())")
                    .setParameter(1, auth.staffId)
                    .setParameter(2, String.valueOf(bookingId))
                    .setParameter(3, "created_by_staff_id=" + auth.staffId + "; slot_id=" + slotId + "; license_plate=" + licensePlate)
                    .executeUpdate();
            em.getTransaction().commit();

            response.getWriter().write("{\"success\":true,\"bookingId\":" + bookingId
                    + ",\"ticketId\":" + ticket.getTicketId()
                    + ",\"qrText\":\"" + escapeJson(ticket.getQrText())
                    + "\",\"message\":\"Booking created successfully by staff\"}");
        } catch (Exception exception) {
            throw new ServletException(exception);
        } finally {
            em.close();
        }
    }

    private void handleGetSlots(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Integer vehicleType = parseInteger(request.getParameter("vehicleType"));
        Date arrivalTime = parseDate(request.getParameter("arrivalTime"));
        Date departureTime = parseDate(request.getParameter("departureTime"));

        if (vehicleType == null || arrivalTime == null || departureTime == null || !departureTime.after(arrivalTime)) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "INVALID_PARAMS", "Provide valid vehicleType, arrivalTime, and departureTime.");
            return;
        }

        EntityManager em = JpaFactory.getEntityManagerFactory().createEntityManager();
        try {
            String sql = "SELECT ps.slot_id, ps.slot_code, ps.slot_type, pa.area_code "
                    + "FROM dbo.Parking_slot ps "
                    + "JOIN dbo.Parking_area pa ON pa.area_id = ps.area_id "
                    + "JOIN dbo.Vehicle_type vt ON vt.vehicle_type_id = ? "
                    + "WHERE LOWER(LTRIM(RTRIM(ps.status))) NOT IN ('maintenance', 'out of service') "
                    + "AND LOWER(LTRIM(RTRIM(ps.slot_type))) = LOWER(LTRIM(RTRIM(vt.type_name))) "
                    + "AND NOT EXISTS (SELECT 1 FROM dbo.Booking b WHERE b.slot_id = ps.slot_id "
                    + "AND LOWER(LTRIM(RTRIM(b.status))) IN ('active','occupied','pending-approval','needs-review') "
                    + "AND b.target_time < ? "
                    + "AND COALESCE(b.departure_time, DATEADD(hour, 2, b.target_time)) > ?) "
                    + "ORDER BY pa.area_code, ps.slot_code";
            List rows = em.createNativeQuery(sql)
                    .setParameter(1, vehicleType)
                    .setParameter(2, departureTime)
                    .setParameter(3, arrivalTime)
                    .getResultList();

            StringBuilder json = new StringBuilder("{\"success\":true,\"slots\":[");
            for (int i = 0; i < rows.size(); i++) {
                if (i > 0) json.append(',');
                Object[] row = (Object[]) rows.get(i);
                json.append("{\"slotId\":").append(row[0])
                        .append(",\"slotCode\":\"").append(escapeJson(row[1].toString()))
                        .append("\",\"slotType\":\"").append(escapeJson(row[2].toString()))
                        .append("\",\"areaCode\":\"").append(escapeJson(row[3].toString())).append("\"}");
            }
            response.getWriter().write(json.append("]}").toString());
        } finally {
            em.close();
        }
    }

    private Booking findByIdempotencyKey(EntityManager em, String key) {
        try {
            return em.createQuery("SELECT b FROM Booking b WHERE b.idempotencyKey = :key", Booking.class)
                    .setParameter("key", key)
                    .getSingleResult();
        } catch (javax.persistence.NoResultException e) {
            return null;
        }
    }

    private boolean blank(String value) { return value == null || value.trim().isEmpty(); }
    private String trim(String value) { return value == null ? null : value.trim(); }
    private String defaultValue(String value, String fallback) { return blank(value) ? fallback : value.trim(); }
    private Integer parseInteger(String value) { try { return blank(value) ? null : Integer.valueOf(value.trim()); } catch (Exception e) { return null; } }
    private String escapeJson(String value) { return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\r", "\\r").replace("\n", "\\n"); }

    private Date parseDate(String value) {
        if (blank(value)) return null;
        try {
            return new SimpleDateFormat("yyyy-MM-dd'T'HH:mm").parse(value.trim());
        } catch (Exception e) {
            try {
                return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").parse(value.trim());
            } catch (Exception e2) {
                return null;
            }
        }
    }

    private static final class AuthContext {
        final int staffId;
        AuthContext(int staffId) { this.staffId = staffId; }
    }
}
