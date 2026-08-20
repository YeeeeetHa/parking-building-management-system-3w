package controller.assignment;

import controller.BaseHttpServlet;
import dao.AuditlogJpaController;
import dao.BuildingJpaController;
import dao.StaffJpaController;
import dao.StaffassignmentJpaController;
import dto.Building;
import dto.Floor;
import dto.Parkingarea;
import dto.Staff;
import dto.Staffassignment;
import java.io.IOException;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import utils.AuthUtils;
import utils.HelperUtils;
import utils.JpaFactory;
import utils.SessionManager;

/**
 * Staff shift assignment API.
 *
 * <p>Endpoints under {@code /api/v1/staff-assignments}:
 * <ul>
 *   <li>GET / — list (manager, admin)</li>
 *   <li>GET /{id} — detail (manager, admin)</li>
 *   <li>GET /my — current user's assignments</li>
 *   <li>GET /on-duty — ACTIVE assignments (manager, admin)</li>
 *   <li>GET /assignable-staff — dropdown (manager, admin)</li>
 *   <li>GET /buildings — ACTIVE buildings dropdown (manager, admin)</li>
 *   <li>POST / — create SCHEDULED (manager, admin)</li>
 *   <li>PUT /{id} — update SCHEDULED (manager, admin)</li>
 *   <li>POST /{id}/start|complete|cancel — status transitions</li>
 * </ul>
 */
@WebServlet(name = "StaffAssignmentController", urlPatterns = {
    "/api/v1/staff-assignments",
    "/api/v1/staff-assignments/*"
})
public class StaffAssignmentController extends BaseHttpServlet {

    private static final long serialVersionUID = 1L;

    private final StaffassignmentJpaController assignmentDao = JpaFactory.getStaffAssignmentController();
    private final StaffJpaController staffDao = JpaFactory.getStaffController();
    private final BuildingJpaController buildingDao = JpaFactory.getBuildingController();
    private final AuditlogJpaController auditDao = JpaFactory.getAuditlogController();
    private final SessionManager sessionDao = new SessionManager(JpaFactory.getStaffController());

    @Override
    protected String getAllowedMethods() {
        return "GET, POST, PUT, OPTIONS";
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        request.setCharacterEncoding("UTF-8");
        try {
            String[] segments = StaffAssignmentSupport.pathSegments(request.getPathInfo());
            if (segments.length == 0) {
                handleList(request, response);
                return;
            }
            String first = segments[0].toLowerCase(Locale.ROOT);
            if ("my".equals(first)) {
                handleMy(request, response);
                return;
            }
            if ("on-duty".equals(first)) {
                handleOnDuty(request, response);
                return;
            }
            if ("assignable-staff".equals(first)) {
                handleAssignableStaff(request, response);
                return;
            }
            if ("buildings".equals(first)) {
                handleBuildings(request, response);
                return;
            }
            Integer id = StaffAssignmentSupport.positiveInteger(segments[0]);
            if (id != null && segments.length == 1) {
                handleDetail(request, response, id);
                return;
            }
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
        } catch (RuntimeException exception) {
            log("Unable to handle staff-assignment GET.", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to load staff assignments.");
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        request.setCharacterEncoding("UTF-8");
        try {
            String[] segments = StaffAssignmentSupport.pathSegments(request.getPathInfo());
            if (segments.length == 0) {
                handleCreate(request, response);
                return;
            }
            if (segments.length == 2) {
                Integer id = StaffAssignmentSupport.positiveInteger(segments[0]);
                String action = segments[1].toLowerCase(Locale.ROOT);
                if (id != null && "start".equals(action)) {
                    handleTransition(request, response, id, StaffassignmentJpaController.STATUS_ACTIVE,
                            "STAFF_ASSIGNMENT_STARTED", "Shift started.");
                    return;
                }
                if (id != null && "complete".equals(action)) {
                    handleTransition(request, response, id, StaffassignmentJpaController.STATUS_COMPLETED,
                            "STAFF_ASSIGNMENT_COMPLETED", "Shift completed.");
                    return;
                }
                if (id != null && "cancel".equals(action)) {
                    handleTransition(request, response, id, StaffassignmentJpaController.STATUS_CANCELLED,
                            "STAFF_ASSIGNMENT_CANCELLED", "Shift cancelled.");
                    return;
                }
            }
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
        } catch (RuntimeException exception) {
            log("Unable to handle staff-assignment POST.", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to process staff assignment.");
        }
    }

    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        request.setCharacterEncoding("UTF-8");
        try {
            String[] segments = StaffAssignmentSupport.pathSegments(request.getPathInfo());
            if (segments.length == 1) {
                Integer id = StaffAssignmentSupport.positiveInteger(segments[0]);
                if (id != null) {
                    handleUpdate(request, response, id);
                    return;
                }
            }
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
        } catch (RuntimeException exception) {
            log("Unable to handle staff-assignment PUT.", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to update staff assignment.");
        }
    }

    private void handleList(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String token = AuthUtils.requireRole(request, response, sessionDao, "manager", "admin");
        if (token == null) {
            return;
        }
        Date from = StaffAssignmentSupport.parseDate(request.getParameter("from"));
        Date to = StaffAssignmentSupport.parseDate(request.getParameter("to"));
        Integer buildingId = StaffAssignmentSupport.positiveInteger(request.getParameter("buildingId"));
        Integer staffId = StaffAssignmentSupport.positiveInteger(request.getParameter("staffId"));
        String status = StaffAssignmentSupport.trim(request.getParameter("status"));
        if (!status.isEmpty() && !StaffAssignmentSupport.isValidStatusFilter(status)) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid status filter.");
            return;
        }
        List<Staffassignment> rows = assignmentDao.list(from, to, buildingId,
                status.isEmpty() ? null : status, staffId);
        writeAssignmentList(response, rows);
    }

    private void handleDetail(HttpServletRequest request, HttpServletResponse response, Integer id)
            throws IOException {
        String token = AuthUtils.requireRole(request, response, sessionDao, "manager", "admin");
        if (token == null) {
            return;
        }
        Staffassignment assignment = assignmentDao.find(id);
        if (assignment == null) {
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "Assignment not found.");
            return;
        }
        response.setStatus(HttpServletResponse.SC_OK);
        response.getWriter().write(StaffAssignmentSupport.toAssignmentJson(assignment));
    }

    private void handleMy(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String token = AuthUtils.requireRole(request, response, sessionDao,
                "staff", "attendant", "manager", "admin");
        if (token == null) {
            return;
        }
        Staff me = StaffAssignmentSupport.resolveStaff(sessionDao, token);
        if (me == null) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Unable to resolve staff session.");
            return;
        }
        Date from = StaffAssignmentSupport.parseDate(request.getParameter("from"));
        Date to = StaffAssignmentSupport.parseDate(request.getParameter("to"));
        List<Staffassignment> rows = assignmentDao.listByStaffId(me.getStaffId(), from, to);
        writeAssignmentList(response, rows);
    }

    private void handleOnDuty(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String token = AuthUtils.requireRole(request, response, sessionDao, "manager", "admin");
        if (token == null) {
            return;
        }
        Integer buildingId = StaffAssignmentSupport.positiveInteger(request.getParameter("buildingId"));
        List<Staffassignment> rows = assignmentDao.listOnDuty(buildingId);
        writeAssignmentList(response, rows);
    }

    private void handleAssignableStaff(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        String token = AuthUtils.requireRole(request, response, sessionDao, "manager", "admin");
        if (token == null) {
            return;
        }
        List<Staff> staffList = staffDao.listAssignableStaff();
        StringBuilder json = new StringBuilder("[");
        boolean first = true;
        for (Staff s : staffList) {
            if (!first) {
                json.append(',');
            }
            first = false;
            json.append('{')
                    .append("\"staffId\":").append(s.getStaffId()).append(',')
                    .append("\"name\":").append(StaffAssignmentSupport.jsonString(s.getName())).append(',')
                    .append("\"role\":").append(StaffAssignmentSupport.jsonString(s.getRole())).append(',')
                    .append("\"email\":").append(StaffAssignmentSupport.jsonString(s.getEmail()))
                    .append('}');
        }
        json.append(']');
        response.setStatus(HttpServletResponse.SC_OK);
        response.getWriter().write(json.toString());
    }

    private void handleBuildings(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        String token = AuthUtils.requireRole(request, response, sessionDao, "manager", "admin");
        if (token == null) {
            return;
        }
        List<Building> buildings = buildingDao.findBuildingEntities();
        StringBuilder json = new StringBuilder("[");
        boolean first = true;
        for (Building b : buildings) {
            if (b == null) {
                continue;
            }
            String status = b.getStatus() == null ? "ACTIVE" : b.getStatus().trim();
            if (!"ACTIVE".equalsIgnoreCase(status)) {
                continue;
            }
            if (!first) {
                json.append(',');
            }
            first = false;
            json.append('{')
                    .append("\"buildingId\":").append(b.getBuildingId() == null ? "null" : b.getBuildingId()).append(',')
                    .append("\"code\":").append(StaffAssignmentSupport.jsonString(b.getCode())).append(',')
                    .append("\"name\":").append(StaffAssignmentSupport.jsonString(b.getName())).append(',')
                    .append("\"status\":").append(StaffAssignmentSupport.jsonString(status))
                    .append('}');
        }
        json.append(']');
        response.setStatus(HttpServletResponse.SC_OK);
        response.getWriter().write(json.toString());
    }

    private void handleCreate(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String token = AuthUtils.requireRole(request, response, sessionDao, "manager", "admin");
        if (token == null) {
            return;
        }
        Staff actor = StaffAssignmentSupport.resolveStaff(sessionDao, token);
        if (actor == null) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Unable to resolve staff session.");
            return;
        }

        String body = StaffAssignmentSupport.readBody(request);
        AssignmentPayload payload = parsePayload(request, body);
        if (payload.errorMessage != null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, payload.errorMessage);
            return;
        }

        String validationError = validateReferences(payload, null);
        if (validationError != null) {
            int status = validationError.startsWith("OVERLAP:")
                    ? HttpServletResponse.SC_CONFLICT
                    : HttpServletResponse.SC_BAD_REQUEST;
            writeError(response, status,
                    validationError.startsWith("OVERLAP:")
                            ? validationError.substring("OVERLAP:".length())
                            : validationError);
            return;
        }

        Staffassignment created = assignmentDao.create(
                payload.staff, actor, payload.building, payload.floor, payload.area,
                payload.dutyType, payload.startAt, payload.endAt, payload.note);

        try {
            auditDao.record(actor.getStaffId(), "STAFF_ASSIGNMENT_CREATED", "Staff_assignment",
                    String.valueOf(created.getAssignmentId()),
                    "staffId=" + payload.staff.getStaffId()
                            + "; buildingId=" + payload.building.getBuildingId()
                            + "; dutyType=" + payload.dutyType);
        } catch (RuntimeException exception) {
            log("Assignment created but audit logging failed", exception);
        }

        response.setStatus(HttpServletResponse.SC_CREATED);
        response.getWriter().write(StaffAssignmentSupport.toAssignmentJson(created));
    }

    private void handleUpdate(HttpServletRequest request, HttpServletResponse response, Integer id)
            throws IOException {
        String token = AuthUtils.requireRole(request, response, sessionDao, "manager", "admin");
        if (token == null) {
            return;
        }
        Staff actor = StaffAssignmentSupport.resolveStaff(sessionDao, token);
        if (actor == null) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Unable to resolve staff session.");
            return;
        }

        Staffassignment existing = assignmentDao.find(id);
        if (existing == null) {
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "Assignment not found.");
            return;
        }

        String body = StaffAssignmentSupport.readBody(request);
        AssignmentPayload payload = parsePayload(request, body);
        if (payload.errorMessage != null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, payload.errorMessage);
            return;
        }

        String validationError = validateReferences(payload, id);
        if (validationError != null) {
            int status = validationError.startsWith("OVERLAP:")
                    ? HttpServletResponse.SC_CONFLICT
                    : HttpServletResponse.SC_BAD_REQUEST;
            writeError(response, status,
                    validationError.startsWith("OVERLAP:")
                            ? validationError.substring("OVERLAP:".length())
                            : validationError);
            return;
        }

        try {
            Staffassignment updated = assignmentDao.updateScheduled(
                    id, payload.staff, payload.building, payload.floor, payload.area,
                    payload.dutyType, payload.startAt, payload.endAt, payload.note);
            if (updated == null) {
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "Assignment not found.");
                return;
            }
            try {
                auditDao.record(actor.getStaffId(), "STAFF_ASSIGNMENT_UPDATED", "Staff_assignment",
                        String.valueOf(id),
                        "staffId=" + payload.staff.getStaffId()
                                + "; buildingId=" + payload.building.getBuildingId());
            } catch (RuntimeException exception) {
                log("Assignment updated but audit logging failed", exception);
            }
            response.setStatus(HttpServletResponse.SC_OK);
            response.getWriter().write(StaffAssignmentSupport.toAssignmentJson(updated));
        } catch (IllegalStateException ex) {
            if ("ONLY_SCHEDULED_EDITABLE".equals(ex.getMessage())) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                        "Only SCHEDULED assignments can be edited.");
                return;
            }
            throw ex;
        }
    }

    private void handleTransition(HttpServletRequest request, HttpServletResponse response,
            Integer id, String newStatus, String auditAction, String successMessage) throws IOException {
        String token = AuthUtils.requireRole(request, response, sessionDao, "manager", "admin");
        if (token == null) {
            return;
        }
        Staff actor = StaffAssignmentSupport.resolveStaff(sessionDao, token);
        if (actor == null) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Unable to resolve staff session.");
            return;
        }

        try {
            Staffassignment updated = assignmentDao.transitionStatus(id, newStatus);
            if (updated == null) {
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "Assignment not found.");
                return;
            }
            try {
                auditDao.record(actor.getStaffId(), auditAction, "Staff_assignment",
                        String.valueOf(id), "status=" + newStatus);
            } catch (RuntimeException exception) {
                log("Assignment transition succeeded but audit logging failed", exception);
            }
            response.setStatus(HttpServletResponse.SC_OK);
            response.getWriter().write("{\"success\":true,\"message\":\""
                    + HelperUtils.escapeJson(successMessage) + "\",\"assignment\":"
                    + StaffAssignmentSupport.toAssignmentJson(updated) + "}");
        } catch (IllegalStateException ex) {
            String code = ex.getMessage();
            if ("START_REQUIRES_SCHEDULED".equals(code)) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                        "Only SCHEDULED assignments can be started.");
                return;
            }
            if ("COMPLETE_REQUIRES_ACTIVE".equals(code)) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                        "Only ACTIVE assignments can be completed.");
                return;
            }
            if ("CANCEL_REQUIRES_SCHEDULED_OR_ACTIVE".equals(code)) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                        "Only SCHEDULED or ACTIVE assignments can be cancelled.");
                return;
            }
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid status transition.");
        }
    }

    private AssignmentPayload parsePayload(HttpServletRequest request, String body) {
        AssignmentPayload payload = new AssignmentPayload();
        Integer staffId = StaffAssignmentSupport.positiveInteger(
                StaffAssignmentSupport.value(request, body, "staffId"));
        Integer buildingId = StaffAssignmentSupport.positiveInteger(
                StaffAssignmentSupport.value(request, body, "buildingId"));
        Integer floorId = StaffAssignmentSupport.positiveInteger(
                StaffAssignmentSupport.value(request, body, "floorId"));
        Integer areaId = StaffAssignmentSupport.positiveInteger(
                StaffAssignmentSupport.value(request, body, "areaId"));
        String dutyTypeRaw = StaffAssignmentSupport.value(request, body, "dutyType");
        String dutyType = StaffAssignmentSupport.trim(dutyTypeRaw).isEmpty()
                ? "BOTH"
                : StaffAssignmentSupport.trim(dutyTypeRaw).toUpperCase(Locale.ROOT);
        Date startAt = StaffAssignmentSupport.parseDate(
                StaffAssignmentSupport.value(request, body, "startAt"));
        Date endAt = StaffAssignmentSupport.parseDate(
                StaffAssignmentSupport.value(request, body, "endAt"));
        String note = StaffAssignmentSupport.trim(
                StaffAssignmentSupport.value(request, body, "note"));
        if (note.isEmpty()) {
            note = null;
        } else if (note.length() > 500) {
            payload.errorMessage = "Note must be at most 500 characters.";
            return payload;
        }

        if (staffId == null) {
            payload.errorMessage = "staffId is required.";
            return payload;
        }
        if (buildingId == null) {
            payload.errorMessage = "buildingId is required.";
            return payload;
        }
        if (startAt == null || endAt == null) {
            payload.errorMessage = "startAt and endAt are required (yyyy-MM-dd'T'HH:mm:ss).";
            return payload;
        }
        if (!endAt.after(startAt)) {
            payload.errorMessage = "endAt must be after startAt.";
            return payload;
        }
        if (!StaffAssignmentSupport.isValidDutyType(dutyType)) {
            payload.errorMessage = "dutyType must be ENTRY, EXIT, or BOTH.";
            return payload;
        }

        payload.staffId = staffId;
        payload.buildingId = buildingId;
        payload.floorId = floorId;
        payload.areaId = areaId;
        payload.dutyType = dutyType;
        payload.startAt = startAt;
        payload.endAt = endAt;
        payload.note = note;
        return payload;
    }

    /**
     * Loads and validates entity references. Returns an error message, or a message
     * prefixed with {@code OVERLAP:} for conflict responses.
     */
    private String validateReferences(AssignmentPayload payload, Integer excludeAssignmentId) {
        Staff staff = staffDao.findStaff(payload.staffId);
        if (staff == null) {
            return "Staff not found.";
        }
        if (!StaffAssignmentSupport.isActiveStaff(staff)) {
            return "Assigned staff must be active.";
        }
        if (!StaffAssignmentSupport.isAssignableRole(staff.getRole())) {
            return "Only staff or attendant roles can be assigned to a shift.";
        }

        Building building = buildingDao.findBuilding(payload.buildingId);
        if (building == null) {
            return "Building not found.";
        }
        if (building.getStatus() != null && !"ACTIVE".equalsIgnoreCase(building.getStatus().trim())) {
            return "Building is not active.";
        }

        Floor floor = null;
        if (payload.floorId != null) {
            floor = assignmentDao.findFloorWithBuilding(payload.floorId);
            if (floor == null) {
                return "Floor not found.";
            }
            if (floor.getBuildingId() == null
                    || floor.getBuildingId().getBuildingId() == null
                    || !floor.getBuildingId().getBuildingId().equals(payload.buildingId)) {
                return "Floor does not belong to the selected building.";
            }
        }

        Parkingarea area = null;
        if (payload.areaId != null) {
            area = assignmentDao.findAreaWithHierarchy(payload.areaId);
            if (area == null) {
                return "Parking area not found.";
            }
            if (area.getFloorId() == null) {
                return "Parking area is not linked to a floor.";
            }
            Floor areaFloor = area.getFloorId();
            Integer areaFloorId = areaFloor.getFloorId();
            if (payload.floorId != null && !payload.floorId.equals(areaFloorId)) {
                return "Parking area does not belong to the selected floor.";
            }
            if (areaFloor.getBuildingId() == null
                    || areaFloor.getBuildingId().getBuildingId() == null
                    || !areaFloor.getBuildingId().getBuildingId().equals(payload.buildingId)) {
                return "Parking area does not belong to the selected building.";
            }
            if (floor == null) {
                floor = areaFloor;
            }
        }

        if (assignmentDao.hasOverlap(payload.staffId, payload.startAt, payload.endAt, excludeAssignmentId)) {
            return "OVERLAP:This staff already has an overlapping SCHEDULED or ACTIVE shift.";
        }

        payload.staff = staff;
        payload.building = building;
        payload.floor = floor;
        payload.area = area;
        return null;
    }

    private void writeAssignmentList(HttpServletResponse response, List<Staffassignment> rows)
            throws IOException {
        StringBuilder json = new StringBuilder("[");
        boolean first = true;
        for (Staffassignment row : rows) {
            if (!first) {
                json.append(',');
            }
            first = false;
            json.append(StaffAssignmentSupport.toAssignmentJson(row));
        }
        json.append(']');
        response.setStatus(HttpServletResponse.SC_OK);
        response.getWriter().write(json.toString());
    }

    private static final class AssignmentPayload {
        Integer staffId;
        Integer buildingId;
        Integer floorId;
        Integer areaId;
        String dutyType;
        Date startAt;
        Date endAt;
        String note;
        String errorMessage;

        Staff staff;
        Building building;
        Floor floor;
        Parkingarea area;
    }
}
