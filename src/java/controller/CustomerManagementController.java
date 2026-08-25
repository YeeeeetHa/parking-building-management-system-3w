package controller;

import dao.BlacklistJpaController;
import dao.CustomerJpaController;
import dto.Booking;
import dto.Customer;
import dto.MonthlyPass;
import dto.Vehicle;
import utils.AuthUtils;
import utils.JpaFactory;
import utils.SessionManager;

import java.io.IOException;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Scanner;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * Administrative controller for staff-led supervision and management of customer accounts.
 * Provides endpoint functionalities for auditing customer directories, reviewing activity histories
 * (including parking reservations and monthly subscription usage), modifying account states (suspension, lockout recovery),
 * and applying security measures such as blacklisting problem accounts or vehicles.
 *
 * <p>Endpoints available:
 * <ul>
 *   <li>GET  /api/v1/admin/customers — retrieves a paginated directory of customer accounts with usage metrics</li>
 *   <li>GET  /api/v1/admin/customers/detail?id=XXX — retrieves in-depth history and linked records for an individual account</li>
 *   <li>POST /api/v1/admin/customers/status — modifies account status (ACTIVE, SUSPENDED, LOCKED) and clears security lockouts when reactivated</li>
 *   <li>POST /api/v1/admin/customers/blacklist — records customer identifiers and registered vehicle plates into the facility blacklist</li>
 * </ul>
 * </p>
 *
 * @author SmartParking Team
 */
@WebServlet(name = "CustomerManagementController", urlPatterns = {
    "/api/v1/admin/customers",
    "/api/v1/admin/customers/*"
})
public class CustomerManagementController extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private final CustomerJpaController customerDao = JpaFactory.getCustomerController();
    private final BlacklistJpaController blacklistDao = JpaFactory.getBlacklistController();
    private final SessionManager staffSessionStore = new SessionManager(JpaFactory.getStaffController());

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "GET, POST, PUT, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");
        response.setStatus(HttpServletResponse.SC_OK);
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJsonResponse(response);

        String token = AuthUtils.requireRole(request, response, staffSessionStore, "manager", "staff", "attendant");
        if (token == null) {
            return; // AuthUtils has already written the 401/403 response
        }

        String pathInfo = request.getPathInfo();
        if (pathInfo == null) pathInfo = "";

        try {
            if (pathInfo.equals("/detail") || (request.getParameter("id") != null && !request.getParameter("id").trim().isEmpty())) {
                handleViewCustomerDetail(request, response);
            } else if (pathInfo.isEmpty() || pathInfo.equals("/") || pathInfo.equals("/list")) {
                handleListAllCustomers(request, response);
            } else {
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "Unknown customer management endpoint requested.");
            }
        } catch (Exception ex) {
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "An internal administrative error occurred: " + ex.getMessage());
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJsonResponse(response);

        // Customer status changes and direct blacklist enforcement are reviewer-level actions.
        String token = AuthUtils.requireRole(request, response, staffSessionStore, "admin", "manager");
        if (token == null) {
            return;
        }

        String pathInfo = request.getPathInfo();
        if (pathInfo == null) pathInfo = "";

        String body = readRequestBody(request);

        try {
            if (pathInfo.equals("/status")) {
                handleUpdateStatus(response, body);
            } else if (pathInfo.equals("/blacklist")) {
                handleBlacklistCustomer(token, response, body);
            } else {
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "Unknown action endpoint for customer management.");
            }
        } catch (Exception ex) {
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Failed to complete administrative operation: " + ex.getMessage());
        }
    }

    /**
     * Returns one page of the customer directory with engagement metrics.
     * Query params: page, pageSize, q, status, startDate, endDate, minBookings, minPasses.
     */
    private void handleListAllCustomers(HttpServletRequest request, HttpServletResponse response) throws Exception {
        int pageSize = parsePositiveInt(request.getParameter("pageSize"), 10, 50);
        int page = parsePositiveInt(request.getParameter("page"), 1, Integer.MAX_VALUE);

        CustomerJpaController.DirectoryFilter filter = new CustomerJpaController.DirectoryFilter();
        String q = request.getParameter("q");
        if (q != null && !q.trim().isEmpty()) {
            filter.queryText = q.trim();
        }
        filter.status = mapStatusFilter(request.getParameter("status"));
        filter.startDate = parseDateParam(request.getParameter("startDate"), false);
        filter.endExclusive = parseDateParam(request.getParameter("endDate"), true);
        filter.minBookings = parseOptionalNonNegativeInt(request.getParameter("minBookings"));
        filter.minPasses = parseOptionalNonNegativeInt(request.getParameter("minPasses"));

        int total = customerDao.countDirectory(filter);
        int totalPages = total == 0 ? 0 : (int) Math.ceil(total / (double) pageSize);
        if (totalPages > 0 && page > totalPages) {
            page = totalPages;
        } else if (total == 0) {
            page = 1;
        }

        int firstResult = (page - 1) * pageSize;
        List<Customer> customers = total == 0
                ? new ArrayList<Customer>()
                : customerDao.findDirectoryPage(filter, firstResult, pageSize);

        List<Integer> ids = new ArrayList<Integer>(customers.size());
        for (Customer c : customers) {
            if (c.getCustomerId() != null) {
                ids.add(c.getCustomerId());
            }
        }
        CustomerJpaController.ActivityCounts activity = customerDao.countActivityByCustomerIds(ids);

        StringBuilder json = new StringBuilder("{\"success\":true,\"customers\":[");
        boolean first = true;
        Date now = new Date();
        for (Customer c : customers) {
            if (!first) json.append(",");
            first = false;
            int totalBookings = activity.bookingsFor(c.getCustomerId());
            int totalPasses = activity.passesFor(c.getCustomerId());
            boolean isLocked = c.getLockedUntil() != null && c.getLockedUntil().after(now);

            json.append("{")
                .append("\"customerId\":").append(c.getCustomerId()).append(",")
                .append("\"name\":\"").append(escapeJson(c.getName())).append("\",")
                .append("\"email\":\"").append(escapeJson(c.getEmail())).append("\",")
                .append("\"status\":\"").append(escapeJson(c.getStatus())).append("\",")
                .append("\"isLocked\":").append(isLocked).append(",")
                .append("\"failedAttempts\":").append(c.getFailedAttempts() != null ? c.getFailedAttempts() : 0).append(",")
                .append("\"totalBookings\":").append(totalBookings).append(",")
                .append("\"totalPasses\":").append(totalPasses).append(",")
                .append("\"createdAt\":\"").append(formatTimestamp(c.getCreatedAt())).append("\"")
                .append("}");
        }
        json.append("],")
            .append("\"page\":").append(page).append(",")
            .append("\"pageSize\":").append(pageSize).append(",")
            .append("\"total\":").append(total).append(",")
            .append("\"totalPages\":").append(totalPages)
            .append("}");
        response.getWriter().write(json.toString());
    }

    /**
     * Retrieves fine-grained transaction history, vehicle list, and subscription details for a targeted customer ID.
     */
    private void handleViewCustomerDetail(HttpServletRequest request, HttpServletResponse response) throws Exception {
        String idParam = request.getParameter("id");
        if (idParam == null || idParam.trim().isEmpty()) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Missing customer account ID parameter.");
            return;
        }

        Customer c = customerDao.findCustomer(Integer.parseInt(idParam.trim()));
        if (c == null) {
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "Target customer account was not found in the repository.");
            return;
        }

        StringBuilder json = new StringBuilder("{");
        json.append("\"success\":true,\"customer\":{")
            .append("\"customerId\":").append(c.getCustomerId()).append(",")
            .append("\"name\":\"").append(escapeJson(c.getName())).append("\",")
            .append("\"email\":\"").append(escapeJson(c.getEmail())).append("\",")
            .append("\"identityCard\":\"").append(escapeJson(c.getIdentityCard())).append("\",")
            .append("\"address\":\"").append(escapeJson(c.getAddress())).append("\",")
            .append("\"status\":\"").append(escapeJson(c.getStatus())).append("\",")
            .append("\"createdAt\":\"").append(formatTimestamp(c.getCreatedAt())).append("\",");

        // Attach registered vehicles
        json.append("\"vehicles\":[");
        if (c.getVehicleList() != null) {
            boolean firstVeh = true;
            for (Vehicle v : c.getVehicleList()) {
                if (!firstVeh) json.append(",");
                firstVeh = false;
                json.append("{\"vehicleId\":").append(v.getVehicleId()).append(",")
                    .append("\"licensePlate\":\"").append(escapeJson(v.getLicensePlate())).append("\",")
                    .append("\"model\":\"").append(escapeJson(v.getModel())).append("\"}");
            }
        }
        json.append("],");

        // Attach reservation history
        json.append("\"bookings\":[");
        if (c.getBookingList() != null) {
            boolean firstBook = true;
            for (Booking b : c.getBookingList()) {
                if (!firstBook) json.append(",");
                firstBook = false;
                String slotName = b.getSlotId() != null ? b.getSlotId().getSlotCode() : "Unspecified";
                json.append("{\"bookingId\":").append(b.getBookingId()).append(",")
                    .append("\"slotNumber\":\"").append(escapeJson(slotName)).append("\",")
                    .append("\"licensePlate\":\"").append(escapeJson(b.getLicensePlate())).append("\",")
                    .append("\"status\":\"").append(escapeJson(b.getStatus())).append("\",")
                    .append("\"sourceType\":\"").append(escapeJson(b.getSourceType())).append("\",")
                    .append("\"checkInTime\":\"").append(formatTimestamp(b.getTargetTime())).append("\",")
                    .append("\"checkOutTime\":\"").append(formatTimestamp(b.getDepartureTime())).append("\"}");
            }
        }
        json.append("],");

        // Attach monthly pass history
        json.append("\"monthlyPasses\":[");
        if (c.getMonthlyPassList() != null) {
            boolean firstPass = true;
            for (MonthlyPass mp : c.getMonthlyPassList()) {
                if (!firstPass) json.append(",");
                firstPass = false;
                String planName = mp.getPlan() != null ? mp.getPlan().getPlanName() : "Standard Subscription";
                
                String model = "";
                String color = "";
                if (mp.getLicensePlate() != null) {
                    javax.persistence.EntityManager em = JpaFactory.getVehicleController().getEntityManager();
                    try {
                        List<dto.Vehicle> vList = em.createNamedQuery("Vehicle.findByLicensePlate", dto.Vehicle.class)
                            .setParameter("licensePlate", mp.getLicensePlate())
                            .getResultList();
                        if (!vList.isEmpty()) {
                            dto.Vehicle v = vList.get(0);
                            if (v.getModel() != null) model = v.getModel();
                            if (v.getColor() != null) color = v.getColor();
                        }
                    } catch (Exception ex) {
                        // ignore
                    } finally {
                        em.close();
                    }
                }

                json.append("{\"passId\":").append(mp.getPassId()).append(",")
                    .append("\"passCode\":\"").append(escapeJson(mp.getPassCode())).append("\",")
                    .append("\"planName\":\"").append(escapeJson(planName)).append("\",")
                    .append("\"licensePlate\":\"").append(escapeJson(mp.getLicensePlate())).append("\",")
                    .append("\"model\":\"").append(escapeJson(model)).append("\",")
                    .append("\"color\":\"").append(escapeJson(color)).append("\",")
                    .append("\"status\":\"").append(escapeJson(mp.getStatus())).append("\",")
                    .append("\"startDate\":\"").append(formatTimestamp(mp.getStartDate())).append("\",")
                    .append("\"endDate\":\"").append(formatTimestamp(mp.getEndDate())).append("\"}");
            }
        }
        json.append("]}}");

        response.getWriter().write(json.toString());
    }

    /**
     * Updates an account's administrative state. Reactivating an account clears previous failed authentication strikes and lift lockouts.
     */
    private void handleUpdateStatus(HttpServletResponse response, String body) throws Exception {
        String customerIdStr = parseJsonAttribute(body, "customerId");
        String newStatus = parseJsonAttribute(body, "status");

        if (customerIdStr == null || newStatus == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Both customer ID and target status are mandatory.");
            return;
        }

        Customer customer = customerDao.findCustomer(Integer.parseInt(customerIdStr.trim()));
        if (customer == null) {
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "Specified customer profile could not be retrieved.");
            return;
        }

        String cleanStatus = newStatus.trim().toUpperCase();
        if (!cleanStatus.equals("ACTIVE") && !cleanStatus.equals("LOCKED") && !cleanStatus.equals("SUSPENDED")) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid account status specified. Accepted values: ACTIVE, LOCKED, SUSPENDED.");
            return;
        }

        customer.setStatus(cleanStatus);
        // Automatically relieve security lockouts when staff explicitly restores account active state
        if (cleanStatus.equals("ACTIVE")) {
            customer.setFailedAttempts(0);
            customer.setLockedUntil(null);
        }

        customerDao.edit(customer);
        response.getWriter().write("{\"success\":true,\"message\":\"Customer profile state transitioned successfully to " + cleanStatus + ".\"}");
    }

    /**
     * Enrolls the customer's email address and any associated primary vehicle plates into the facility security blacklist.
     */
    private void handleBlacklistCustomer(String token, HttpServletResponse response, String body) throws Exception {
        String customerIdStr = parseJsonAttribute(body, "customerId");
        String reason = parseJsonAttribute(body, "reason");
        if (customerIdStr == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Target customer ID must be supplied.");
            return;
        }

        Customer cust = customerDao.findCustomer(Integer.parseInt(customerIdStr.trim()));
        if (cust == null) {
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "Specified customer record could not be found.");
            return;
        }

        String staffIdStr = staffSessionStore.getStaffIdByToken(token);
        int staffId = staffIdStr != null ? Integer.parseInt(staffIdStr) : 1;
        String blacklistReason = (reason != null && !reason.trim().isEmpty()) ? reason.trim() : "Administrative enforcement via Customer Management Console.";

        // Blacklist email address and primary vehicle plate if available
        String targetPlate = null;
        if (cust.getVehicleList() != null && !cust.getVehicleList().isEmpty()) {
            targetPlate = cust.getVehicleList().get(0).getLicensePlate();
        } else if (cust.getMonthlyPassList() != null && !cust.getMonthlyPassList().isEmpty()) {
            targetPlate = cust.getMonthlyPassList().get(0).getLicensePlate();
        }

        blacklistDao.create(cust.getName(), cust.getEmail(), targetPlate, blacklistReason, staffId);
        cust.setStatus("SUSPENDED");
        customerDao.edit(cust);

        response.getWriter().write("{\"success\":true,\"message\":\"Customer identifiers registered to system blacklist and account status suspended.\"}");
    }

    private void prepareJsonResponse(HttpServletResponse response) {
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Access-Control-Allow-Origin", "*");
    }

    private void writeError(HttpServletResponse response, int statusCode, String errMessage) throws IOException {
        prepareJsonResponse(response);
        response.setStatus(statusCode);
        response.getWriter().write("{\"success\":false,\"message\":\"" + escapeJson(errMessage) + "\"}");
    }

    private String escapeJson(String rawText) {
        if (rawText == null) return "";
        return rawText.replace("\\", "\\\\").replace("\"", "\\\"")
                      .replace("\n", "\\n").replace("\r", "\\r");
    }

    private String formatTimestamp(Date time) {
        if (time == null) return "";
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(time);
    }

    private String readRequestBody(HttpServletRequest req) throws IOException {
        try (Scanner sc = new Scanner(req.getInputStream(), "UTF-8")) {
            return sc.useDelimiter("\\A").hasNext() ? sc.next() : "";
        }
    }

    private int parsePositiveInt(String raw, int defaultValue, int max) {
        if (raw == null || raw.trim().isEmpty()) return defaultValue;
        try {
            int value = Integer.parseInt(raw.trim());
            if (value < 1) return defaultValue;
            return Math.min(value, max);
        } catch (NumberFormatException ignored) {
            return defaultValue;
        }
    }

    private Integer parseOptionalNonNegativeInt(String raw) {
        if (raw == null || raw.trim().isEmpty()) return null;
        try {
            int value = Integer.parseInt(raw.trim());
            return value < 0 ? null : Integer.valueOf(value);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private Date parseDateParam(String raw, boolean endExclusive) {
        if (raw == null || raw.trim().isEmpty()) return null;
        try {
            SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd");
            fmt.setLenient(false);
            Date parsed = fmt.parse(raw.trim());
            if (!endExclusive) return parsed;
            Calendar cal = Calendar.getInstance();
            cal.setTime(parsed);
            cal.add(Calendar.DATE, 1);
            return cal.getTime();
        } catch (ParseException ignored) {
            return null;
        }
    }

    private String mapStatusFilter(String raw) {
        if (raw == null) return null;
        String status = raw.trim().toLowerCase();
        if (status.isEmpty() || status.equals("all")) return null;
        if (status.equals("active")) return "ACTIVE";
        if (status.equals("suspended")) return "SUSPENDED";
        if (status.equals("blacklisted") || status.equals("locked")) return "LOCKED";
        return null;
    }

    private String parseJsonAttribute(String jsonBody, String attributeName) {
        if (jsonBody == null || jsonBody.isEmpty()) return null;
        String stringRegex = "\"" + attributeName + "\"\\s*:\\s*\"([^\"]+)\"";
        java.util.regex.Pattern p = java.util.regex.Pattern.compile(stringRegex);
        java.util.regex.Matcher m = p.matcher(jsonBody);
        if (m.find()) return m.group(1);
        String numberRegex = "\"" + attributeName + "\"\\s*:\\s*([0-9a-zA-Z._-]+)";
        p = java.util.regex.Pattern.compile(numberRegex);
        m = p.matcher(jsonBody);
        if (m.find()) return m.group(1);
        return null;
    }
}
