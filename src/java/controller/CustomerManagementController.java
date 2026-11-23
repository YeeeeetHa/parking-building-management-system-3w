package controller;

import dao.StaffJpaController;
import dao.VehicleJpaController;
import com.google.gson.JsonObject;
import dao.BlacklistJpaController;
import dao.CustomerJpaController;
import dto.Booking;
import dto.Customer;
import dto.MonthlyPass;
import dto.Vehicle;
import utils.AuthUtils;
import utils.JpaFactory;
import utils.JsonResponse;
import utils.SessionManager;

import java.io.IOException;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Map;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * Administrative controller for staff-led supervision and management of customer accounts
 * ({@code /api/v1/customers}).
 *
 * <p>Endpoints available:
 * <ul>
 *   <li>GET  /api/v1/customers                — retrieves a paginated directory of customer accounts</li>
 *   <li>GET  /api/v1/customers/{id}           — retrieves in-depth history and linked records</li>
 *   <li>PUT  /api/v1/customers/{id}/status    — modifies account status (ACTIVE, SUSPENDED, LOCKED)</li>
 *   <li>POST /api/v1/customers/{id}/blacklist — blacklists customer email &amp; plates</li>
 * </ul>
 * </p>
 *
 * @author SmartParking Team
 */
@WebServlet(name = "CustomerManagementController", urlPatterns = {
    "/api/v1/customers",
    "/api/v1/customers/*"
})
public class CustomerManagementController extends BaseHttpServlet {

    private static final long serialVersionUID = 1L;

    private final CustomerJpaController customerDao = JpaFactory.get(CustomerJpaController.class);
    private final BlacklistJpaController blacklistDao = JpaFactory.get(BlacklistJpaController.class);
    private final SessionManager staffSessionStore = new SessionManager(JpaFactory.get(StaffJpaController.class));

    @Override protected String getAllowedMethods() { return "GET, POST, PUT, OPTIONS"; }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        JsonResponse.prepare(response);

        String token = AuthUtils.requireRole(request, response, staffSessionStore,
                "admin", "manager", "staff", "attendant");
        if (token == null) {
            return; // AuthUtils has already written the 401/403 response
        }

        String[] segs = pathSegments(request);

        try {
            if (segs.length == 0) {
                handleListAllCustomers(request, response);
            } else if (segs.length == 1) {
                handleViewCustomerDetail(response, segs[0]);
            } else {
                JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND,
                        "Unknown customer management endpoint requested.");
            }
        } catch (Exception ex) {
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "An internal administrative error occurred: " + ex.getMessage());
        }
    }

    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        JsonResponse.prepare(response);
        request.setCharacterEncoding("UTF-8");

        String token = AuthUtils.requireRole(request, response, staffSessionStore, "admin", "manager");
        if (token == null) {
            return;
        }

        String[] segs = pathSegments(request);
        String body = readBody(request);
        try {
            if (segs.length == 2 && "status".equalsIgnoreCase(segs[1])) {
                handleUpdateStatus(request, response, body, segs[0]);
            } else {
                JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND,
                        "Unknown action endpoint for customer management.");
            }
        } catch (Exception ex) {
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to complete administrative operation: " + ex.getMessage());
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        JsonResponse.prepare(response);
        request.setCharacterEncoding("UTF-8");

        // Customer direct blacklist enforcement is a reviewer-level action.
        String token = AuthUtils.requireRole(request, response, staffSessionStore, "admin", "manager");
        if (token == null) {
            return;
        }

        String[] segs = pathSegments(request);
        String body = readBody(request);

        try {
            if (segs.length == 2 && "blacklist".equalsIgnoreCase(segs[1])) {
                handleBlacklistCustomer(token, request, response, body, segs[0]);
            } else {
                JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND,
                        "Unknown action endpoint for customer management.");
            }
        } catch (Exception ex) {
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to complete administrative operation: " + ex.getMessage());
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

        Date now = new Date();
        List<Object> items = JsonResponse.mapList(customers, c -> JsonResponse.obj(
                "customerId", c.getCustomerId(), "name", JsonResponse.str(c.getName()),
                "email", JsonResponse.str(c.getEmail()), "status", JsonResponse.str(c.getStatus()),
                "isLocked", c.getLockedUntil() != null && c.getLockedUntil().after(now),
                "failedAttempts", c.getFailedAttempts() != null ? c.getFailedAttempts() : 0,
                "totalBookings", activity.bookingsFor(c.getCustomerId()),
                "totalPasses", activity.passesFor(c.getCustomerId()),
                "createdAt", JsonResponse.fmtDate(c.getCreatedAt(), "yyyy-MM-dd HH:mm:ss")));

        JsonResponse.ok(response, "customers", items,
                "page", page, "pageSize", pageSize, "total", total, "totalPages", totalPages);
    }

    /**
     * Retrieves fine-grained transaction history, vehicle list, and subscription details for a targeted customer ID.
     */
    private void handleViewCustomerDetail(HttpServletResponse response, String idParam) throws Exception {
        Integer customerId = parsePositiveInt(idParam);
        if (customerId == null) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid customer account ID.");
            return;
        }

        Customer c = customerDao.findCustomer(customerId.intValue());
        if (c == null) {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND,
                    "Target customer account was not found in the repository.");
            return;
        }

        List<Object> vehicles = JsonResponse.mapList(c.getVehicleList(), v -> JsonResponse.obj(
                "vehicleId", v.getVehicleId(),
                "licensePlate", JsonResponse.str(v.getLicensePlate()),
                "model", JsonResponse.str(v.getModel())));

        List<Object> bookings = JsonResponse.mapList(c.getBookingList(), b -> {
            String slotName = b.getSlotId() != null ? JsonResponse.str(b.getSlotId().getSlotCode()) : "Unspecified";
            return JsonResponse.obj(
                    "bookingId", b.getBookingId(), "slotNumber", slotName,
                    "licensePlate", JsonResponse.str(b.getLicensePlate()),
                    "status", JsonResponse.str(b.getStatus()),
                    "sourceType", JsonResponse.str(b.getSourceType()),
                    "checkInTime", JsonResponse.fmtDate(b.getTargetTime(), "yyyy-MM-dd HH:mm:ss"),
                    "checkOutTime", JsonResponse.fmtDate(b.getDepartureTime(), "yyyy-MM-dd HH:mm:ss"));
        });

        List<Object> monthlyPasses = JsonResponse.mapList(c.getMonthlyPassList(), mp -> {
            String planName = mp.getPlan() != null ? JsonResponse.str(mp.getPlan().getPlanName()) : "Standard Subscription";
            String model = "";
            String color = "";
            if (mp.getLicensePlate() != null) {
                javax.persistence.EntityManager em = JpaFactory.get(VehicleJpaController.class).getEntityManager();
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
            return JsonResponse.obj(
                    "passId", mp.getPassId(), "passCode", JsonResponse.str(mp.getPassCode()),
                    "planName", planName, "licensePlate", JsonResponse.str(mp.getLicensePlate()),
                    "model", model, "color", color, "status", JsonResponse.str(mp.getStatus()),
                    "startDate", JsonResponse.fmtDate(mp.getStartDate(), "yyyy-MM-dd HH:mm:ss"),
                    "endDate", JsonResponse.fmtDate(mp.getEndDate(), "yyyy-MM-dd HH:mm:ss"));
        });

        Map<String, Object> customer = JsonResponse.obj(
                "customerId", c.getCustomerId(), "name", JsonResponse.str(c.getName()),
                "email", JsonResponse.str(c.getEmail()), "identityCard", JsonResponse.str(c.getIdentityCard()),
                "address", JsonResponse.str(c.getAddress()), "status", JsonResponse.str(c.getStatus()),
                "createdAt", JsonResponse.fmtDate(c.getCreatedAt(), "yyyy-MM-dd HH:mm:ss"),
                "vehicles", vehicles, "bookings", bookings, "monthlyPasses", monthlyPasses);

        JsonResponse.ok(response, "customer", customer);
    }

    /**
     * Updates an account's administrative state. Reactivating an account clears previous failed authentication strikes and lift lockouts.
     */
    private void handleUpdateStatus(HttpServletRequest request, HttpServletResponse response,
            String body, String pathCustomerId) throws Exception {
        JsonObject json = parseJsonObject(body);
        Map<String, String> form = parseFormBody(body);
        Integer customerId = parsePositiveInt(pathCustomerId);
        String newStatus = extractParam(request, json, form, "status");

        if (customerId == null || newStatus == null || newStatus.trim().isEmpty()) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Both customer ID and target status are mandatory.");
            return;
        }

        Customer customer = customerDao.findCustomer(customerId.intValue());
        if (customer == null) {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND,
                    "Specified customer profile could not be retrieved.");
            return;
        }

        String cleanStatus = newStatus.trim().toUpperCase();
        if (!cleanStatus.equals("ACTIVE") && !cleanStatus.equals("LOCKED") && !cleanStatus.equals("SUSPENDED")) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Invalid account status specified. Accepted values: ACTIVE, LOCKED, SUSPENDED.");
            return;
        }

        customer.setStatus(cleanStatus);
        // Automatically relieve security lockouts when staff explicitly restores account active state
        if (cleanStatus.equals("ACTIVE")) {
            customer.setFailedAttempts(0);
            customer.setLockedUntil(null);
        }

        customerDao.edit(customer);
        JsonResponse.ok(response, "message",
                "Customer profile state transitioned successfully to " + cleanStatus + ".");
    }

    /**
     * Enrolls the customer's email address and any associated primary vehicle plates into the facility security blacklist.
     */
    private void handleBlacklistCustomer(String token, HttpServletRequest request,
            HttpServletResponse response, String body, String pathCustomerId) throws Exception {
        JsonObject json = parseJsonObject(body);
        Map<String, String> form = parseFormBody(body);
        Integer customerId = parsePositiveInt(pathCustomerId);
        String reason = extractParam(request, json, form, "reason");
        if (customerId == null) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Target customer ID must be valid.");
            return;
        }

        Customer cust = customerDao.findCustomer(customerId.intValue());
        if (cust == null) {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND,
                    "Specified customer record could not be found.");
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

        JsonResponse.ok(response, "message",
                "Customer identifiers registered to system blacklist and account status suspended.");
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
}
