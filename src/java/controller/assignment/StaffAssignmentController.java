package controller.assignment;

import controller.BaseHttpServlet;
import dao.AuditlogJpaController;
import dao.BuildingJpaController;
import dao.ShifttemplateJpaController;
import dao.StaffJpaController;
import dao.StaffassignmentJpaController;
import dto.Building;
import dto.Floor;
import dto.Parkingarea;
import dto.Shifttemplate;
import dto.Staff;
import dto.Staffassignment;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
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
 *   <li>GET /my/current — current, next, and today's assignments for the session user</li>
 *   <li>GET /on-duty — ACTIVE assignments (manager, admin)</li>
 *   <li>GET /assignable-staff — dropdown (manager, admin)</li>
 *   <li>GET /buildings — ACTIVE buildings dropdown (manager, admin)</li>
 *   <li>GET /areas — parking areas of a floor</li>
 *   <li>GET /board — coverage grid (manager, admin)</li>
 *   <li>GET /available — staff free vs busy for a slot</li>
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
    private final ShifttemplateJpaController templateDao = JpaFactory.getShiftTemplateController();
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
                if (segments.length >= 2 && "current".equalsIgnoreCase(segments[1])) {
                    handleMyCurrent(request, response);
                    return;
                }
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
            if ("floors".equals(first)) {
                handleFloors(request, response);
                return;
            }
            if ("areas".equals(first)) {
                handleAreas(request, response);
                return;
            }
            if ("board".equals(first)) {
                handleBoard(request, response);
                return;
            }
            if ("available".equals(first)) {
                handleAvailable(request, response);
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
            if (segments.length == 1 && "bulk".equalsIgnoreCase(segments[0])) {
                handleBulk(request, response);
                return;
            }
            if (segments.length == 1 && "copy-week".equalsIgnoreCase(segments[0])) {
                handleCopyWeek(request, response);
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
        if (from == null && to == null) {
            Date[] range = StaffAssignmentSupport.defaultMyRange();
            from = range[0];
            to = range[1];
        }
        List<Staffassignment> rows = assignmentDao.listByStaffId(me.getStaffId(), from, to);
        writeAssignmentList(response, rows);
    }

    private void handleMyCurrent(HttpServletRequest request, HttpServletResponse response) throws IOException {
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
        Date now = new Date();
        Date from = StaffAssignmentSupport.combineDateAndTime(
                StaffAssignmentSupport.addDays(StaffAssignmentSupport.startOfDay(now), -1), "18:00:00");
        Date to = StaffAssignmentSupport.addDays(now, 14);
        List<Staffassignment> rows = assignmentDao.listByStaffId(me.getStaffId(), from, to);

        Staffassignment current = null;
        Staffassignment next = null;
        List<Staffassignment> today = new ArrayList<Staffassignment>();
        for (Staffassignment row : rows) {
            String status = StaffAssignmentSupport.effectiveStatus(row);
            if ("REMOVED".equals(status)) {
                continue;
            }
            if (StaffAssignmentSupport.overlapsDay(row, now)) {
                today.add(row);
            }
            if (current == null && "ON_DUTY".equals(status)) {
                current = row;
            }
            if (next == null && "WAITING".equals(status)
                    && row.getStartAt() != null && row.getStartAt().after(now)) {
                next = row;
            }
        }

        StringBuilder json = new StringBuilder();
        json.append('{');
        json.append("\"current\":").append(current == null ? "null" : StaffAssignmentSupport.toAssignmentJson(current));
        json.append(",\"next\":").append(next == null ? "null" : StaffAssignmentSupport.toAssignmentJson(next));
        json.append(",\"today\":[");
        boolean first = true;
        for (Staffassignment row : today) {
            if (!first) {
                json.append(',');
            }
            first = false;
            json.append(StaffAssignmentSupport.toAssignmentJson(row));
        }
        json.append("]}");
        response.setStatus(HttpServletResponse.SC_OK);
        response.getWriter().write(json.toString());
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

    private void handleFloors(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String token = AuthUtils.requireRole(request, response, sessionDao, "manager", "admin");
        if (token == null) {
            return;
        }
        Integer buildingId = StaffAssignmentSupport.positiveInteger(request.getParameter("buildingId"));
        if (buildingId == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "buildingId is required.");
            return;
        }
        List<Floor> floors = assignmentDao.listActiveFloorsByBuilding(buildingId);
        StringBuilder json = new StringBuilder("[");
        boolean first = true;
        for (Floor f : floors) {
            if (!first) {
                json.append(',');
            }
            first = false;
            json.append('{')
                    .append("\"floorId\":").append(f.getFloorId()).append(',')
                    .append("\"floorCode\":").append(StaffAssignmentSupport.jsonString(f.getFloorCode())).append(',')
                    .append("\"name\":").append(StaffAssignmentSupport.jsonString(f.getName())).append(',')
                    .append("\"buildingId\":")
                    .append(f.getBuildingId() == null ? "null" : String.valueOf(f.getBuildingId().getBuildingId()))
                    .append('}');
        }
        json.append(']');
        response.setStatus(HttpServletResponse.SC_OK);
        response.getWriter().write(json.toString());
    }

    private void handleAreas(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String token = AuthUtils.requireRole(request, response, sessionDao, "manager", "admin");
        if (token == null) {
            return;
        }
        Integer floorId = StaffAssignmentSupport.positiveInteger(request.getParameter("floorId"));
        if (floorId == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "floorId is required.");
            return;
        }
        List<Parkingarea> areas = assignmentDao.listActiveAreasByFloor(floorId);
        StringBuilder json = new StringBuilder("[");
        boolean first = true;
        for (Parkingarea area : areas) {
            if (!first) {
                json.append(',');
            }
            first = false;
            json.append('{')
                    .append("\"areaId\":").append(area.getAreaId()).append(',')
                    .append("\"areaCode\":").append(StaffAssignmentSupport.jsonString(area.getAreaCode())).append(',')
                    .append("\"description\":").append(StaffAssignmentSupport.jsonString(area.getDescription())).append(',')
                    .append("\"floorId\":")
                    .append(area.getFloorId() == null ? "null" : String.valueOf(area.getFloorId().getFloorId()))
                    .append('}');
        }
        json.append(']');
        response.setStatus(HttpServletResponse.SC_OK);
        response.getWriter().write(json.toString());
    }

    private void handleBoard(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String token = AuthUtils.requireRole(request, response, sessionDao, "manager", "admin");
        if (token == null) {
            return;
        }
        Integer buildingId = StaffAssignmentSupport.positiveInteger(request.getParameter("buildingId"));
        Date from = StaffAssignmentSupport.parseDate(request.getParameter("from"));
        Date to = StaffAssignmentSupport.parseDate(request.getParameter("to"));
        if (buildingId == null || from == null || to == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "buildingId, from and to are required (yyyy-MM-dd).");
            return;
        }
        Building building = buildingDao.findBuilding(buildingId);
        if (building == null) {
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "Building not found.");
            return;
        }
        if (building.getStatus() != null && !"ACTIVE".equalsIgnoreCase(building.getStatus().trim())) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Building is not active.");
            return;
        }
        from = StaffAssignmentSupport.startOfDay(from);
        to = StaffAssignmentSupport.startOfDay(to);
        if (to.before(from)) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "to must be on or after from.");
            return;
        }
        BoardSnapshot board = buildBoard(building, from, to);
        response.setStatus(HttpServletResponse.SC_OK);
        response.getWriter().write(board.toJson());
    }

    private void handleAvailable(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String token = AuthUtils.requireRole(request, response, sessionDao, "manager", "admin");
        if (token == null) {
            return;
        }
        Date startAt = StaffAssignmentSupport.parseDate(request.getParameter("startAt"));
        Date endAt = StaffAssignmentSupport.parseDate(request.getParameter("endAt"));
        if (startAt == null || endAt == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "startAt and endAt are required (yyyy-MM-dd'T'HH:mm:ss).");
            return;
        }
        if (!endAt.after(startAt)) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "endAt must be after startAt.");
            return;
        }
        Integer buildingId = StaffAssignmentSupport.positiveInteger(request.getParameter("buildingId"));
        Integer floorId = StaffAssignmentSupport.positiveInteger(request.getParameter("floorId"));
        Integer shiftTemplateId = StaffAssignmentSupport.positiveInteger(request.getParameter("shiftTemplateId"));
        Date weekFrom = StaffAssignmentSupport.parseDate(request.getParameter("weekFrom"));
        Date weekTo = StaffAssignmentSupport.parseDate(request.getParameter("weekTo"));
        if (weekFrom == null) {
            weekFrom = StaffAssignmentSupport.startOfIsoWeek(startAt);
        } else {
            weekFrom = StaffAssignmentSupport.startOfDay(weekFrom);
        }
        if (weekTo == null) {
            weekTo = StaffAssignmentSupport.addDays(weekFrom, 6);
        } else {
            weekTo = StaffAssignmentSupport.startOfDay(weekTo);
        }
        Date weekQueryTo = StaffAssignmentSupport.addDays(weekTo, 2);
        final Date weekFromBound = weekFrom;
        final Date weekToBound = weekTo;
        final List<Staffassignment> weekRows = assignmentDao.list(weekFromBound, weekQueryTo, buildingId, null, null);
        List<Staff> staffList = staffDao.listAssignableStaff();
        List<Staff> available = new ArrayList<Staff>();
        StringBuilder busyJson = new StringBuilder("[");
        boolean firstBusy = true;
        for (int i = 0; i < staffList.size(); i++) {
            Staff staff = staffList.get(i);
            Integer staffId = staff.getStaffId();
            int shiftsThisWeek = countShiftsThisWeek(weekRows, staffId, weekFromBound, weekToBound);
            Staffassignment onPost = null;
            if (buildingId != null && floorId != null) {
                onPost = assignmentDao.findPostAssignmentForStaff(staffId, buildingId, floorId, startAt, endAt,
                        shiftTemplateId);
            }
            if (onPost != null) {
                if (!firstBusy) {
                    busyJson.append(',');
                }
                firstBusy = false;
                busyJson.append(availableStaffJson(staff, shiftsThisWeek, "SAME_SLOT",
                        StaffAssignmentSupport.conflictDetail(onPost)));
                continue;
            }
            Staffassignment overlap = assignmentDao.findFirstOverlap(staffId, startAt, endAt);
            if (overlap != null) {
                if (!firstBusy) {
                    busyJson.append(',');
                }
                firstBusy = false;
                busyJson.append(availableStaffJson(staff, shiftsThisWeek, "OVERLAP",
                        StaffAssignmentSupport.conflictDetail(overlap)));
                continue;
            }
            available.add(staff);
        }
        busyJson.append(']');
        Collections.sort(available, new Comparator<Staff>() {
            @Override
            public int compare(Staff left, Staff right) {
                int leftCount = countShiftsThisWeek(weekRows, left.getStaffId(), weekFromBound, weekToBound);
                int rightCount = countShiftsThisWeek(weekRows, right.getStaffId(), weekFromBound, weekToBound);
                if (leftCount != rightCount) {
                    return leftCount - rightCount;
                }
                String leftName = left.getName() == null ? "" : left.getName();
                String rightName = right.getName() == null ? "" : right.getName();
                return leftName.compareToIgnoreCase(rightName);
            }
        });
        StringBuilder availableOut = new StringBuilder("[");
        for (int i = 0; i < available.size(); i++) {
            if (i > 0) {
                availableOut.append(',');
            }
            Staff staff = available.get(i);
            int shiftsThisWeek = countShiftsThisWeek(weekRows, staff.getStaffId(), weekFromBound, weekToBound);
            availableOut.append(availableStaffJson(staff, shiftsThisWeek, null, null));
        }
        availableOut.append(']');
        response.setStatus(HttpServletResponse.SC_OK);
        response.getWriter().write("{\"available\":" + availableOut
                + ",\"busy\":" + busyJson + "}");
    }

    private String availableStaffJson(Staff staff, int shiftsThisWeek, String reason, String detail) {
        StringBuilder json = new StringBuilder();
        json.append('{')
                .append("\"staffId\":").append(StaffAssignmentSupport.jsonNumber(staff.getStaffId())).append(',')
                .append("\"name\":").append(StaffAssignmentSupport.jsonString(staff.getName())).append(',')
                .append("\"role\":").append(StaffAssignmentSupport.jsonString(staff.getRole())).append(',')
                .append("\"shiftsThisWeek\":").append(shiftsThisWeek);
        if (reason != null) {
            json.append(",\"reason\":").append(StaffAssignmentSupport.jsonString(reason));
            json.append(",\"detail\":").append(StaffAssignmentSupport.jsonString(detail));
        }
        json.append('}');
        return json.toString();
    }

    private void handleBulk(HttpServletRequest request, HttpServletResponse response) throws IOException {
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
        List<Integer> staffIds = StaffAssignmentSupport.extractJsonIntArray(body, "staffIds");
        if (staffIds.isEmpty()) {
            Integer one = StaffAssignmentSupport.positiveInteger(StaffAssignmentSupport.value(request, body, "staffId"));
            if (one != null) {
                staffIds.add(one);
            }
        }
        List<String> dates = StaffAssignmentSupport.extractJsonStringArray(body, "dates");
        if (dates.isEmpty()) {
            String oneDate = StaffAssignmentSupport.trim(StaffAssignmentSupport.value(request, body, "date"));
            if (!oneDate.isEmpty()) {
                dates.add(oneDate);
            }
        }
        Integer buildingId = StaffAssignmentSupport.positiveInteger(
                StaffAssignmentSupport.value(request, body, "buildingId"));
        Integer floorId = StaffAssignmentSupport.positiveInteger(
                StaffAssignmentSupport.value(request, body, "floorId"));
        Integer areaId = StaffAssignmentSupport.positiveInteger(
                StaffAssignmentSupport.value(request, body, "areaId"));
        Integer templateId = StaffAssignmentSupport.positiveInteger(
                StaffAssignmentSupport.value(request, body, "shiftTemplateId"));
        String preset = StaffAssignmentSupport.trim(
                StaffAssignmentSupport.value(request, body, "preset")).toLowerCase(Locale.ROOT);
        String startTime = StaffAssignmentSupport.trim(StaffAssignmentSupport.value(request, body, "startTime"));
        String endTime = StaffAssignmentSupport.trim(StaffAssignmentSupport.value(request, body, "endTime"));
        if (staffIds.isEmpty() || dates.isEmpty() || buildingId == null || floorId == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "staffIds, dates, buildingId and floorId are required.");
            return;
        }

        Shifttemplate template = null;
        if (templateId != null) {
            template = templateDao.find(templateId);
            if (template == null) {
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "Shift template not found.");
                return;
            }
            if (!template.isActive()) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Shift template is not active.");
                return;
            }
        }

        Building building = buildingDao.findBuilding(buildingId);
        if (building == null) {
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "Building not found.");
            return;
        }
        if (building.getStatus() != null && !"ACTIVE".equalsIgnoreCase(building.getStatus().trim())) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Building is not active.");
            return;
        }

        Floor floorMeta = assignmentDao.findFloorWithBuilding(floorId);
        String floorCode = floorMeta == null ? null : floorMeta.getFloorCode();
        String shiftName = template == null ? null : template.getName();
        Map<Integer, String> staffNames = new HashMap<Integer, String>();
        for (int s = 0; s < staffIds.size(); s++) {
            Staff person = staffDao.findStaff(staffIds.get(s));
            if (person != null) {
                staffNames.put(staffIds.get(s), person.getName());
            }
        }

        BulkResult result = new BulkResult();
        Date rangeFrom = null;
        for (int s = 0; s < staffIds.size(); s++) {
            for (int d = 0; d < dates.size(); d++) {
                Date[] range = template != null
                        ? rangeFromTemplateDate(dates.get(d), template)
                        : resolveShiftRange(dates.get(d), preset, startTime, endTime);
                if (range == null) {
                    result.skipped++;
                    result.addError(staffIds.get(s), dates.get(d), "INVALID_TIME",
                            staffNames.get(staffIds.get(s)), floorCode, shiftName);
                    continue;
                }
                Date dayStart = StaffAssignmentSupport.startOfDay(range[0]);
                if (rangeFrom == null || dayStart.before(rangeFrom)) {
                    rangeFrom = dayStart;
                }
                AssignmentPayload payload = new AssignmentPayload();
                payload.staffId = staffIds.get(s);
                payload.buildingId = buildingId;
                payload.floorId = floorId;
                payload.areaId = areaId;
                payload.dutyType = "BOTH";
                payload.startAt = range[0];
                payload.endAt = range[1];
                payload.template = template;
                String validationError = validateReferences(payload, null);
                if (validationError != null) {
                    result.skipped++;
                    String reason = "INVALID";
                    if (validationError.startsWith("OVERLAP:")) {
                        reason = "OVERLAP";
                    } else if (validationError.startsWith("POST_FULL:")) {
                        reason = "POST_FULL";
                    } else if (validationError.startsWith("SHIFT_ENDED:")) {
                        reason = "SHIFT_ENDED";
                    } else if (validationError.startsWith("SHIFT_STARTED:")) {
                        reason = "SHIFT_STARTED";
                    }
                    result.addError(staffIds.get(s), dates.get(d), reason,
                            staffNames.get(staffIds.get(s)), floorCode, shiftName);
                    continue;
                }
                assignmentDao.create(payload.staff, actor, payload.building, payload.floor, payload.area,
                        payload.dutyType, payload.startAt, payload.endAt, null, payload.template);
                result.created++;
            }
        }
        if (rangeFrom != null) {
            Date weekFrom = StaffAssignmentSupport.startOfIsoWeek(rangeFrom);
            Date weekTo = StaffAssignmentSupport.addDays(weekFrom, 6);
            BoardSnapshot board = buildBoard(building, weekFrom, weekTo);
            result.openRemaining = board.open;
        }
        try {
            auditDao.record(actor.getStaffId(), "STAFF_ASSIGNMENT_BULK", "Staff_assignment",
                    null, "created=" + result.created + "; skipped=" + result.skipped
                    + "; buildingId=" + buildingId);
        } catch (RuntimeException exception) {
            log("Bulk assign succeeded but audit logging failed", exception);
        }
        writeBulkResult(response, result);
    }

    private void handleCopyWeek(HttpServletRequest request, HttpServletResponse response) throws IOException {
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
        Date fromWeekStart = StaffAssignmentSupport.parseDate(
                StaffAssignmentSupport.value(request, body, "fromWeekStart"));
        Date toWeekStart = StaffAssignmentSupport.parseDate(
                StaffAssignmentSupport.value(request, body, "toWeekStart"));
        Integer buildingId = StaffAssignmentSupport.positiveInteger(
                StaffAssignmentSupport.value(request, body, "buildingId"));
        if (fromWeekStart == null || toWeekStart == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "fromWeekStart and toWeekStart are required (yyyy-MM-dd).");
            return;
        }
        if (buildingId == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "buildingId is required.");
            return;
        }
        Building building = buildingDao.findBuilding(buildingId);
        if (building == null) {
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "Building not found.");
            return;
        }
        if (building.getStatus() != null && !"ACTIVE".equalsIgnoreCase(building.getStatus().trim())) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Building is not active.");
            return;
        }
        fromWeekStart = StaffAssignmentSupport.startOfDay(fromWeekStart);
        toWeekStart = StaffAssignmentSupport.startOfDay(toWeekStart);
        Date fromEnd = StaffAssignmentSupport.addDays(fromWeekStart, 7);
        List<Staffassignment> source = assignmentDao.list(fromWeekStart, fromEnd, buildingId, null, null);
        int shiftDays = (int) ((toWeekStart.getTime() - fromWeekStart.getTime()) / (24L * 60L * 60L * 1000L));
        BulkResult result = new BulkResult();
        for (int i = 0; i < source.size(); i++) {
            Staffassignment row = source.get(i);
            if (row.getStatus() != null && "CANCELLED".equalsIgnoreCase(row.getStatus().trim())) {
                continue;
            }
            Date startAt = StaffAssignmentSupport.addDays(row.getStartAt(), shiftDays);
            Date endAt = StaffAssignmentSupport.addDays(row.getEndAt(), shiftDays);
            AssignmentPayload payload = new AssignmentPayload();
            payload.staffId = row.getStaffId() == null ? null : row.getStaffId().getStaffId();
            payload.buildingId = row.getBuildingId() == null ? null : row.getBuildingId().getBuildingId();
            payload.floorId = row.getFloorId() == null ? null : row.getFloorId().getFloorId();
            payload.areaId = row.getAreaId() == null ? null : row.getAreaId().getAreaId();
            payload.dutyType = row.getDutyType() == null ? "BOTH" : row.getDutyType();
            payload.startAt = startAt;
            payload.endAt = endAt;
            payload.template = row.getShiftTemplateId();
            if (payload.floorId == null) {
                result.skipped++;
                result.addError(payload.staffId, StaffAssignmentSupport.formatDate(startAt), "MISSING_FLOOR", row);
                continue;
            }
            if (StaffAssignmentSupport.shiftHasStarted(payload.startAt)) {
                result.skipped++;
                result.addError(payload.staffId, StaffAssignmentSupport.formatDate(startAt), "SHIFT_STARTED", row);
                continue;
            }
            if (StaffAssignmentSupport.shiftHasEnded(payload.endAt)) {
                result.skipped++;
                result.addError(payload.staffId, StaffAssignmentSupport.formatDate(startAt), "SHIFT_ENDED", row);
                continue;
            }
            String validationError = validateReferences(payload, null);
            if (validationError != null) {
                result.skipped++;
                String reason = "INVALID";
                if (validationError.startsWith("OVERLAP:")) {
                    reason = "OVERLAP";
                } else if (validationError.startsWith("POST_FULL:")) {
                    reason = "POST_FULL";
                } else if (validationError.startsWith("SHIFT_ENDED:")) {
                    reason = "SHIFT_ENDED";
                } else if (validationError.startsWith("SHIFT_STARTED:")) {
                    reason = "SHIFT_STARTED";
                }
                result.addError(payload.staffId, StaffAssignmentSupport.formatDate(startAt), reason, row);
                continue;
            }
            assignmentDao.create(payload.staff, actor, payload.building, payload.floor, payload.area,
                    payload.dutyType, payload.startAt, payload.endAt, row.getNote(), payload.template);
            result.created++;
        }
        Date destTo = StaffAssignmentSupport.addDays(toWeekStart, 6);
        BoardSnapshot board = buildBoard(building, toWeekStart, destTo);
        result.openRemaining = board.open;
        try {
            auditDao.record(actor.getStaffId(), "STAFF_ASSIGNMENT_COPY_WEEK", "Staff_assignment",
                    null, "created=" + result.created + "; skipped=" + result.skipped
                    + "; buildingId=" + buildingId);
        } catch (RuntimeException exception) {
            log("Copy-week succeeded but audit logging failed", exception);
        }
        writeBulkResult(response, result);
    }

    private Date[] rangeFromTemplateDate(String dateKey, Shifttemplate template) {
        Date day = StaffAssignmentSupport.parseDate(dateKey);
        if (day == null) {
            return null;
        }
        return StaffAssignmentSupport.rangeFromTemplate(template, StaffAssignmentSupport.startOfDay(day));
    }

    private Date[] resolveShiftRange(String dateKey, String preset, String startTime, String endTime) {
        Date day = StaffAssignmentSupport.parseDate(dateKey);
        if (day == null) {
            return null;
        }
        day = StaffAssignmentSupport.startOfDay(day);
        if ("morning".equals(preset) || preset == null || preset.isEmpty()) {
            return new Date[] {
                    StaffAssignmentSupport.combineDateAndTime(day, "06:00:00"),
                    StaffAssignmentSupport.combineDateAndTime(day, "14:00:00")
            };
        }
        if ("afternoon".equals(preset)) {
            return new Date[] {
                    StaffAssignmentSupport.combineDateAndTime(day, "14:00:00"),
                    StaffAssignmentSupport.combineDateAndTime(day, "22:00:00")
            };
        }
        if ("night".equals(preset)) {
            return new Date[] {
                    StaffAssignmentSupport.combineDateAndTime(day, "22:00:00"),
                    StaffAssignmentSupport.combineDateAndTime(StaffAssignmentSupport.addDays(day, 1), "06:00:00")
            };
        }
        if ("custom".equals(preset)) {
            if (startTime.isEmpty() || endTime.isEmpty()) {
                return null;
            }
            if (startTime.length() == 5) {
                startTime = startTime + ":00";
            }
            if (endTime.length() == 5) {
                endTime = endTime + ":00";
            }
            Date startAt = StaffAssignmentSupport.combineDateAndTime(day, startTime);
            Date endAt = StaffAssignmentSupport.combineDateAndTime(day, endTime);
            if (!endAt.after(startAt)) {
                endAt = StaffAssignmentSupport.addDays(endAt, 1);
            }
            return new Date[] { startAt, endAt };
        }
        return null;
    }

    private void writeBulkResult(HttpServletResponse response, BulkResult result) throws IOException {
        response.setStatus(HttpServletResponse.SC_OK);
        StringBuilder json = new StringBuilder();
        json.append("{\"created\":").append(result.created)
                .append(",\"skipped\":").append(result.skipped)
                .append(",\"errors\":").append(result.errorsJson());
        if (result.openRemaining >= 0) {
            json.append(",\"openRemaining\":").append(result.openRemaining);
        }
        json.append('}');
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
            if (payload.errorMessage.startsWith("TEMPLATE_NOT_FOUND:")) {
                writeError(response, HttpServletResponse.SC_NOT_FOUND,
                        payload.errorMessage.substring("TEMPLATE_NOT_FOUND:".length()));
                return;
            }
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, payload.errorMessage);
            return;
        }

        String validationError = validateReferences(payload, null);
        if (validationError != null) {
            int status = HttpServletResponse.SC_BAD_REQUEST;
            String message = validationError;
            if (validationError.startsWith("OVERLAP:")) {
                status = HttpServletResponse.SC_CONFLICT;
                message = validationError.substring("OVERLAP:".length());
            } else if (validationError.startsWith("POST_FULL:")) {
                status = HttpServletResponse.SC_CONFLICT;
                message = validationError.substring("POST_FULL:".length());
            } else if (validationError.startsWith("SHIFT_ENDED:")) {
                message = validationError.substring("SHIFT_ENDED:".length());
            } else if (validationError.startsWith("SHIFT_STARTED:")) {
                message = validationError.substring("SHIFT_STARTED:".length());
            }
            writeError(response, status, message);
            return;
        }

        Staffassignment created = assignmentDao.create(
                payload.staff, actor, payload.building, payload.floor, payload.area,
                payload.dutyType, payload.startAt, payload.endAt, payload.note, payload.template);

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
        // validateReferences only sees the incoming window, so a finished shift could be
        // edited by supplying a future endAt. Judge the row by the hours it already has.
        if (StaffAssignmentSupport.shiftHasStarted(existing.getStartAt())) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Cannot edit a shift that has already started.");
            return;
        }
        if (StaffAssignmentSupport.shiftHasEnded(existing.getEndAt())) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Cannot edit a shift that has already ended.");
            return;
        }

        String body = StaffAssignmentSupport.readBody(request);
        AssignmentPayload payload = parsePayload(request, body);
        if (payload.errorMessage != null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, payload.errorMessage);
            return;
        }
        if (payload.template == null) {
            payload.template = existing.getShiftTemplateId();
        }

        String validationError = validateReferences(payload, id);
        if (validationError != null) {
            int status = HttpServletResponse.SC_BAD_REQUEST;
            String message = validationError;
            if (validationError.startsWith("OVERLAP:")) {
                status = HttpServletResponse.SC_CONFLICT;
                message = validationError.substring("OVERLAP:".length());
            } else if (validationError.startsWith("POST_FULL:")) {
                status = HttpServletResponse.SC_CONFLICT;
                message = validationError.substring("POST_FULL:".length());
            } else if (validationError.startsWith("SHIFT_ENDED:")) {
                message = validationError.substring("SHIFT_ENDED:".length());
            } else if (validationError.startsWith("SHIFT_STARTED:")) {
                message = validationError.substring("SHIFT_STARTED:".length());
            }
            writeError(response, status, message);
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

        // start and complete record what really happened; cancel would rewrite it.
        if (StaffassignmentJpaController.STATUS_CANCELLED.equals(newStatus)) {
            Staffassignment existing = assignmentDao.find(id);
            if (existing == null) {
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "Assignment not found.");
                return;
            }
            String effective = StaffAssignmentSupport.effectiveStatus(existing);
            if ("ON_DUTY".equals(effective)) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                        "Cannot remove a shift that is currently on duty.");
                return;
            }
            if ("DONE".equals(effective)) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                        "Cannot remove a shift that has already ended.");
                return;
            }
            if ("REMOVED".equals(effective)) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                        "This shift has already been removed.");
                return;
            }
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
            if ("CANCEL_REQUIRES_SCHEDULED".equals(code)
                    || "CANCEL_REQUIRES_SCHEDULED_OR_ACTIVE".equals(code)) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                        "Only SCHEDULED assignments can be cancelled.");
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
        Integer templateId = StaffAssignmentSupport.positiveInteger(
                StaffAssignmentSupport.value(request, body, "shiftTemplateId"));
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

        if (templateId != null) {
            Shifttemplate template = templateDao.find(templateId);
            if (template == null) {
                payload.errorMessage = "TEMPLATE_NOT_FOUND:Shift template not found.";
                return payload;
            }
            if (!template.isActive()) {
                payload.errorMessage = "TEMPLATE_NOT_FOUND:Shift template is not active.";
                return payload;
            }
            String dateKey = StaffAssignmentSupport.trim(StaffAssignmentSupport.value(request, body, "date"));
            if (dateKey.isEmpty()) {
                payload.errorMessage = "date is required when shiftTemplateId is set (yyyy-MM-dd).";
                return payload;
            }
            Date day = StaffAssignmentSupport.parseDate(dateKey);
            if (day == null) {
                payload.errorMessage = "date must be yyyy-MM-dd.";
                return payload;
            }
            Date[] range = StaffAssignmentSupport.rangeFromTemplate(template, day);
            if (range == null) {
                payload.errorMessage = "Unable to resolve shift hours from the template.";
                return payload;
            }
            startAt = range[0];
            endAt = range[1];
            payload.template = template;
        }

        if (staffId == null) {
            payload.errorMessage = "staffId is required.";
            return payload;
        }
        if (buildingId == null) {
            payload.errorMessage = "buildingId is required.";
            return payload;
        }
        if (floorId == null) {
            payload.errorMessage = "floorId is required.";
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
        } else {
            return "floorId is required.";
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
        if (StaffAssignmentSupport.shiftHasStarted(payload.startAt)) {
            return "SHIFT_STARTED:Cannot assign a shift that has already started.";
        }
        if (StaffAssignmentSupport.shiftHasEnded(payload.endAt)) {
            return "SHIFT_ENDED:Cannot assign a shift that has already ended.";
        }
        if (assignmentDao.isPostFilled(payload.buildingId, payload.floorId, payload.startAt, payload.endAt,
                excludeAssignmentId, payload.template == null ? null : payload.template.getShiftTemplateId())) {
            return "POST_FULL:This post is already filled.";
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
        Shifttemplate template;
    }

    private static final class BulkResult {
        int created;
        int skipped;
        int openRemaining = -1;
        private final StringBuilder errors = new StringBuilder("[");
        private boolean firstError = true;

        void addError(Integer staffId, String date, String reason) {
            addError(staffId, date, reason, null, null, null);
        }

        void addError(Integer staffId, String date, String reason, Staffassignment source) {
            String staffName = null;
            String floorCode = null;
            String shiftName = null;
            if (source != null) {
                if (source.getStaffId() != null) {
                    staffName = source.getStaffId().getName();
                }
                if (source.getFloorId() != null) {
                    floorCode = source.getFloorId().getFloorCode();
                }
                if (source.getShiftTemplateId() != null) {
                    shiftName = source.getShiftTemplateId().getName();
                }
            }
            addError(staffId, date, reason, staffName, floorCode, shiftName);
        }

        void addError(Integer staffId, String date, String reason, String staffName,
                String floorCode, String shiftName) {
            if (!firstError) {
                errors.append(',');
            }
            firstError = false;
            errors.append("{\"staffId\":").append(staffId == null ? "null" : staffId)
                    .append(",\"staffName\":").append(StaffAssignmentSupport.jsonString(staffName))
                    .append(",\"date\":").append(StaffAssignmentSupport.jsonString(date))
                    .append(",\"reason\":").append(StaffAssignmentSupport.jsonString(reason))
                    .append(",\"floorCode\":").append(StaffAssignmentSupport.jsonString(floorCode))
                    .append(",\"shiftName\":").append(StaffAssignmentSupport.jsonString(shiftName))
                    .append('}');
        }

        String errorsJson() {
            return errors.append(']').toString();
        }
    }

    /**
     * Active templates plus inactive ones that still have an assignment in this
     * week so deactivated shifts do not vanish from Coverage / By staff.
     * Always reloads catalog rows so a stale assignment join cannot keep
     * {@code isActive=false} after the database was updated.
     */
    private List<Shifttemplate> templatesForBoard(List<Staffassignment> rows) {
        Set<Integer> usedIds = new HashSet<Integer>();
        for (int i = 0; i < rows.size(); i++) {
            Staffassignment row = rows.get(i);
            if (StaffAssignmentSupport.isCancelled(row)) {
                continue;
            }
            Shifttemplate linked = row.getShiftTemplateId();
            if (linked != null && linked.getShiftTemplateId() != null) {
                usedIds.add(linked.getShiftTemplateId());
            }
        }
        List<Shifttemplate> all = templateDao.list(false);
        List<Shifttemplate> templates = new ArrayList<Shifttemplate>();
        for (int i = 0; i < all.size(); i++) {
            Shifttemplate template = all.get(i);
            if (template.isActive() || usedIds.contains(template.getShiftTemplateId())) {
                templates.add(template);
            }
        }
        Collections.sort(templates, new Comparator<Shifttemplate>() {
            @Override
            public int compare(Shifttemplate left, Shifttemplate right) {
                int leftOrder = left.getSortOrder() == null ? 0 : left.getSortOrder().intValue();
                int rightOrder = right.getSortOrder() == null ? 0 : right.getSortOrder().intValue();
                if (leftOrder != rightOrder) {
                    return leftOrder - rightOrder;
                }
                String leftName = left.getName() == null ? "" : left.getName();
                String rightName = right.getName() == null ? "" : right.getName();
                return leftName.compareToIgnoreCase(rightName);
            }
        });
        return templates;
    }

    private BoardSnapshot buildBoard(Building building, Date from, Date to) {
        List<Floor> floors = assignmentDao.listActiveFloorsByBuilding(building.getBuildingId());
        Date queryTo = StaffAssignmentSupport.addDays(to, 2);
        List<Staffassignment> rows = assignmentDao.list(from, queryTo, building.getBuildingId(), null, null);
        List<Shifttemplate> templates = templatesForBoard(rows);
        List<Staff> staffList = staffDao.listAssignableStaff();
        List<Date> days = StaffAssignmentSupport.eachDay(from, to);

        BoardSnapshot board = new BoardSnapshot();
        board.building = building;
        board.floors = floors;
        board.templates = templates;
        board.staff = staffList;
        board.from = from;
        board.to = to;
        board.rows = rows;

        Set<Integer> consumed = new HashSet<Integer>();
        Map<Integer, Set<String>> hoursByTemplate = new HashMap<Integer, Set<String>>();

        int open = 0;
        int filled = 0;
        int missed = 0;
        int total = floors.size() * templates.size() * days.size();
        StringBuilder cells = new StringBuilder("[");
        boolean firstCell = true;
        for (int t = 0; t < templates.size(); t++) {
            Shifttemplate template = templates.get(t);
            for (int d = 0; d < days.size(); d++) {
                Date day = days.get(d);
                Date[] planned = StaffAssignmentSupport.rangeFromTemplate(template, day);
                if (planned == null) {
                    continue;
                }
                for (int f = 0; f < floors.size(); f++) {
                    Floor floor = floors.get(f);
                    List<Staffassignment> matches = new ArrayList<Staffassignment>();
                    for (int r = 0; r < rows.size(); r++) {
                        Staffassignment row = rows.get(r);
                        if (StaffAssignmentSupport.assignmentMatchesCell(row, floor.getFloorId(),
                                template.getShiftTemplateId(), planned[0], planned[1])) {
                            matches.add(row);
                            if (row.getAssignmentId() != null) {
                                consumed.add(row.getAssignmentId());
                            }
                            rememberHours(hoursByTemplate, template.getShiftTemplateId(), row);
                        }
                    }

                    // A filled cell reports the hours its assignment was scheduled for, so
                    // editing the template later cannot rewrite what a past week looked like.
                    Date cellStart = planned[0];
                    Date cellEnd = planned[1];
                    if (!matches.isEmpty()) {
                        Staffassignment first = matches.get(0);
                        if (first.getStartAt() != null && first.getEndAt() != null) {
                            cellStart = first.getStartAt();
                            cellEnd = first.getEndAt();
                        }
                    }
                    String phase = StaffAssignmentSupport.cellPhase(cellStart, cellEnd);
                    boolean assignable = template.isActive() && "UPCOMING".equals(phase);

                    String status = "OPEN";
                    if (matches.size() == 1) {
                        status = "FILLED";
                    } else if (matches.size() > 1) {
                        status = "OVERSTAFFED";
                    }
                    if ("OPEN".equals(status) && assignable) {
                        open++;
                    } else if ("OPEN".equals(status) && !"UPCOMING".equals(phase)) {
                        missed++;
                    } else if (!"OPEN".equals(status)) {
                        filled++;
                    }
                    if (!firstCell) {
                        cells.append(',');
                    }
                    firstCell = false;
                    cells.append('{')
                            .append("\"date\":")
                            .append(StaffAssignmentSupport.jsonString(StaffAssignmentSupport.formatDateKey(day)))
                            .append(',')
                            .append("\"shiftTemplateId\":")
                            .append(StaffAssignmentSupport.jsonNumber(template.getShiftTemplateId())).append(',')
                            .append("\"floorId\":")
                            .append(StaffAssignmentSupport.jsonNumber(floor.getFloorId())).append(',')
                            .append("\"startAt\":")
                            .append(StaffAssignmentSupport.jsonString(StaffAssignmentSupport.formatDate(cellStart)))
                            .append(',')
                            .append("\"endAt\":")
                            .append(StaffAssignmentSupport.jsonString(StaffAssignmentSupport.formatDate(cellEnd)))
                            .append(',')
                            .append("\"plannedStartAt\":")
                            .append(StaffAssignmentSupport.jsonString(StaffAssignmentSupport.formatDate(planned[0])))
                            .append(',')
                            .append("\"plannedEndAt\":")
                            .append(StaffAssignmentSupport.jsonString(StaffAssignmentSupport.formatDate(planned[1])))
                            .append(',')
                            .append("\"status\":").append(StaffAssignmentSupport.jsonString(status)).append(',')
                            .append("\"phase\":").append(StaffAssignmentSupport.jsonString(phase)).append(',')
                            .append("\"assignable\":").append(assignable ? "true" : "false").append(',')
                            .append("\"assignments\":[");
                    for (int m = 0; m < matches.size(); m++) {
                        if (m > 0) {
                            cells.append(',');
                        }
                        cells.append(StaffAssignmentSupport.toAssignmentJson(matches.get(m)));
                    }
                    cells.append("]}");
                }
            }
        }
        cells.append(']');
        board.open = open;
        board.filled = filled;
        board.missed = missed;
        board.total = total;
        board.cellsJson = cells.toString();
        board.hoursByTemplate = hoursByTemplate;
        board.unmatched = collectUnmatched(rows, consumed, from, to);
        return board;
    }

    private static void rememberHours(Map<Integer, Set<String>> sink, Integer templateId,
            Staffassignment row) {
        if (templateId == null || row.getStartAt() == null || row.getEndAt() == null) {
            return;
        }
        Set<String> seen = sink.get(templateId);
        if (seen == null) {
            seen = new LinkedHashSet<String>();
            sink.put(templateId, seen);
        }
        seen.add(StaffAssignmentSupport.formatTime(row.getStartAt())
                + "|" + StaffAssignmentSupport.formatTime(row.getEndAt()));
    }

    /**
     * Assignments inside the visible week that no template cell claimed, typically custom
     * hours or shifts scheduled before their template was edited. Surfaced separately so
     * they never silently disappear from the board.
     */
    private static List<Staffassignment> collectUnmatched(List<Staffassignment> rows,
            Set<Integer> consumed, Date from, Date to) {
        String fromKey = StaffAssignmentSupport.formatDateKey(from);
        String toKey = StaffAssignmentSupport.formatDateKey(to);
        List<Staffassignment> leftovers = new ArrayList<Staffassignment>();
        for (int i = 0; i < rows.size(); i++) {
            Staffassignment row = rows.get(i);
            if (StaffAssignmentSupport.isCancelled(row)) {
                continue;
            }
            if (row.getAssignmentId() != null && consumed.contains(row.getAssignmentId())) {
                continue;
            }
            String startKey = StaffAssignmentSupport.formatDateKey(row.getStartAt());
            if (startKey.compareTo(fromKey) < 0 || startKey.compareTo(toKey) > 0) {
                continue;
            }
            leftovers.add(row);
        }
        return leftovers;
    }

    private int countShiftsThisWeek(List<Staffassignment> rows, Integer staffId, Date weekFrom, Date weekTo) {
        if (staffId == null || rows == null) {
            return 0;
        }
        String fromKey = StaffAssignmentSupport.formatDateKey(weekFrom);
        String toKey = StaffAssignmentSupport.formatDateKey(weekTo);
        int count = 0;
        for (int i = 0; i < rows.size(); i++) {
            Staffassignment row = rows.get(i);
            if (StaffAssignmentSupport.isCancelled(row)) {
                continue;
            }
            if (row.getStaffId() == null || !staffId.equals(row.getStaffId().getStaffId())) {
                continue;
            }
            String startKey = StaffAssignmentSupport.formatDateKey(row.getStartAt());
            if (startKey.compareTo(fromKey) >= 0 && startKey.compareTo(toKey) <= 0) {
                count++;
            }
        }
        return count;
    }

    private static final class BoardSnapshot {
        Building building;
        List<Floor> floors;
        List<Shifttemplate> templates;
        List<Staff> staff;
        List<Staffassignment> rows;
        List<Staffassignment> unmatched;
        Map<Integer, Set<String>> hoursByTemplate;
        Date from;
        Date to;
        int open;
        int filled;
        int missed;
        int total;
        String cellsJson;

        String toJson() {
            StringBuilder json = new StringBuilder();
            json.append('{');
            json.append("\"building\":{")
                    .append("\"buildingId\":")
                    .append(StaffAssignmentSupport.jsonNumber(building.getBuildingId())).append(',')
                    .append("\"code\":").append(StaffAssignmentSupport.jsonString(building.getCode())).append(',')
                    .append("\"name\":").append(StaffAssignmentSupport.jsonString(building.getName()))
                    .append("},");
            json.append("\"templates\":[");
            for (int i = 0; i < templates.size(); i++) {
                if (i > 0) {
                    json.append(',');
                }
                json.append(boardTemplateJson(templates.get(i)));
            }
            json.append("],\"floors\":[");
            for (int i = 0; i < floors.size(); i++) {
                if (i > 0) {
                    json.append(',');
                }
                Floor floor = floors.get(i);
                json.append('{')
                        .append("\"floorId\":").append(StaffAssignmentSupport.jsonNumber(floor.getFloorId()))
                        .append(',')
                        .append("\"floorCode\":").append(StaffAssignmentSupport.jsonString(floor.getFloorCode()))
                        .append(',')
                        .append("\"name\":").append(StaffAssignmentSupport.jsonString(floor.getName()))
                        .append('}');
            }
            json.append("],\"staff\":[");
            int noShifts = 0;
            for (int i = 0; i < staff.size(); i++) {
                if (i > 0) {
                    json.append(',');
                }
                Staff person = staff.get(i);
                int shifts = 0;
                String fromKey = StaffAssignmentSupport.formatDateKey(from);
                String toKey = StaffAssignmentSupport.formatDateKey(to);
                for (int r = 0; r < rows.size(); r++) {
                    Staffassignment row = rows.get(r);
                    if (StaffAssignmentSupport.isCancelled(row)) {
                        continue;
                    }
                    if (row.getStaffId() == null || !person.getStaffId().equals(row.getStaffId().getStaffId())) {
                        continue;
                    }
                    String startKey = StaffAssignmentSupport.formatDateKey(row.getStartAt());
                    if (startKey.compareTo(fromKey) >= 0 && startKey.compareTo(toKey) <= 0) {
                        shifts++;
                    }
                }
                if (shifts == 0) {
                    noShifts++;
                }
                json.append('{')
                        .append("\"staffId\":").append(StaffAssignmentSupport.jsonNumber(person.getStaffId()))
                        .append(',')
                        .append("\"name\":").append(StaffAssignmentSupport.jsonString(person.getName()))
                        .append(',')
                        .append("\"role\":").append(StaffAssignmentSupport.jsonString(person.getRole()))
                        .append(',')
                        .append("\"shiftsThisWeek\":").append(shifts)
                        .append('}');
            }
            json.append("],\"summary\":{")
                    .append("\"open\":").append(open).append(',')
                    .append("\"filled\":").append(filled).append(',')
                    .append("\"missed\":").append(missed).append(',')
                    .append("\"total\":").append(total).append(',')
                    .append("\"staffWithNoShifts\":").append(noShifts)
                    .append("},\"cells\":").append(cellsJson)
                    .append(",\"unmatched\":[");
            if (unmatched != null) {
                for (int i = 0; i < unmatched.size(); i++) {
                    if (i > 0) {
                        json.append(',');
                    }
                    json.append(StaffAssignmentSupport.toAssignmentJson(unmatched.get(i)));
                }
            }
            json.append(']');
            json.append('}');
            return json.toString();
        }

        /** Template plus the hours it actually ran this week (null when the week is empty). */
        private String boardTemplateJson(Shifttemplate template) {
            Set<String> hours = hoursByTemplate == null
                    ? null
                    : hoursByTemplate.get(template.getShiftTemplateId());
            String effectiveStart = null;
            String effectiveEnd = null;
            boolean hoursVary = hours != null && hours.size() > 1;
            if (hours != null && hours.size() == 1) {
                String[] parts = hours.iterator().next().split("\\|");
                effectiveStart = parts[0];
                effectiveEnd = parts.length > 1 ? parts[1] : null;
            }
            return StaffAssignmentSupport.toBoardTemplateJson(template, effectiveStart, effectiveEnd,
                    hoursVary);
        }
    }
}
