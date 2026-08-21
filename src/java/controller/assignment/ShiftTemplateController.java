package controller.assignment;

import controller.BaseHttpServlet;
import dao.AuditlogJpaController;
import dao.ShifttemplateJpaController;
import dto.Shifttemplate;
import dto.Staff;
import java.io.IOException;
import java.util.Date;
import java.util.List;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import utils.AuthUtils;
import utils.JpaFactory;
import utils.SessionManager;

/**
 * CRUD for reusable shift hours ({@code /api/v1/shift-templates}).
 *
 * <ul>
 *   <li>GET / — list (activeOnly default true)</li>
 *   <li>POST / — create</li>
 *   <li>PUT /{id} — update (does not rewrite existing assignments)</li>
 *   <li>POST /{id}/deactivate — soft-disable</li>
 * </ul>
 */
@WebServlet(name = "ShiftTemplateController", urlPatterns = {
    "/api/v1/shift-templates",
    "/api/v1/shift-templates/*"
})
public class ShiftTemplateController extends BaseHttpServlet {

    private static final long serialVersionUID = 1L;

    private final ShifttemplateJpaController templateDao = JpaFactory.getShiftTemplateController();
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
            String token = AuthUtils.requireRole(request, response, sessionDao, "manager", "admin");
            if (token == null) {
                return;
            }
            boolean activeOnly = StaffAssignmentSupport.jsonFlagTrue(request.getParameter("activeOnly"), true);
            List<Shifttemplate> rows = templateDao.list(activeOnly);
            StringBuilder json = new StringBuilder("[");
            for (int i = 0; i < rows.size(); i++) {
                if (i > 0) {
                    json.append(',');
                }
                json.append(StaffAssignmentSupport.toTemplateJson(rows.get(i)));
            }
            json.append(']');
            response.setStatus(HttpServletResponse.SC_OK);
            response.getWriter().write(json.toString());
        } catch (RuntimeException exception) {
            log("Unable to list shift templates.", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to load shift templates.");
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
            if (segments.length == 2 && "deactivate".equalsIgnoreCase(segments[1])) {
                Integer id = StaffAssignmentSupport.positiveInteger(segments[0]);
                if (id != null) {
                    handleDeactivate(request, response, id);
                    return;
                }
            }
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "Endpoint not found.");
        } catch (RuntimeException exception) {
            log("Unable to process shift template POST.", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to process shift template.");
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
            log("Unable to process shift template PUT.", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to update shift template.");
        }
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
        TemplatePayload payload = parseTemplatePayload(request, body, true);
        if (payload.errorMessage != null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, payload.errorMessage);
            return;
        }
        if (templateDao.nameTakenByActive(payload.name, null)) {
            writeError(response, HttpServletResponse.SC_CONFLICT,
                    "An active shift type with this name already exists.");
            return;
        }
        if (hoursTaken(payload.startTime, payload.endTime, payload.crossesMidnight, null)) {
            writeError(response, HttpServletResponse.SC_CONFLICT,
                    "An active shift type already uses these hours.");
            return;
        }
        int sortOrder = payload.sortOrder != null
                ? payload.sortOrder.intValue()
                : nextSortOrder();
        Shifttemplate created = templateDao.create(payload.name, payload.startTime, payload.endTime,
                payload.crossesMidnight, sortOrder);
        try {
            auditDao.record(actor.getStaffId(), "SHIFT_TEMPLATE_CREATED", "Shift_template",
                    String.valueOf(created.getShiftTemplateId()), "name=" + created.getName());
        } catch (RuntimeException exception) {
            log("Shift template created but audit logging failed", exception);
        }
        response.setStatus(HttpServletResponse.SC_CREATED);
        response.getWriter().write(StaffAssignmentSupport.toTemplateJson(created));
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
        Shifttemplate existing = templateDao.find(id);
        if (existing == null) {
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "Shift template not found.");
            return;
        }
        String body = StaffAssignmentSupport.readBody(request);
        TemplatePayload payload = parseTemplatePayload(request, body, false);
        if (payload.errorMessage != null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, payload.errorMessage);
            return;
        }
        boolean becomingActive = payload.isActive == null
                ? existing.isActive()
                : Boolean.TRUE.equals(payload.isActive);
        if (!becomingActive && existing.isActive() && templateDao.countActive() <= 1) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "LAST_ACTIVE_TEMPLATE:At least one active shift type is required.");
            return;
        }
        if (becomingActive && templateDao.nameTakenByActive(payload.name, id)) {
            writeError(response, HttpServletResponse.SC_CONFLICT,
                    "An active shift type with this name already exists.");
            return;
        }
        if (becomingActive && hoursTaken(payload.startTime, payload.endTime, payload.crossesMidnight, id)) {
            writeError(response, HttpServletResponse.SC_CONFLICT,
                    "An active shift type already uses these hours.");
            return;
        }
        int sortOrder = payload.sortOrder != null
                ? payload.sortOrder.intValue()
                : (existing.getSortOrder() == null ? nextSortOrder() : existing.getSortOrder().intValue());
        Shifttemplate updated = templateDao.update(id, payload.name, payload.startTime, payload.endTime,
                payload.crossesMidnight, sortOrder, payload.isActive);
        try {
            auditDao.record(actor.getStaffId(), "SHIFT_TEMPLATE_UPDATED", "Shift_template",
                    String.valueOf(id), "name=" + payload.name
                            + "; hours=" + StaffAssignmentSupport.formatTime(existing.getStartTime())
                            + "-" + StaffAssignmentSupport.formatTime(existing.getEndTime())
                            + " -> " + StaffAssignmentSupport.formatTime(payload.startTime)
                            + "-" + StaffAssignmentSupport.formatTime(payload.endTime));
        } catch (RuntimeException exception) {
            log("Shift template updated but audit logging failed", exception);
        }
        response.setStatus(HttpServletResponse.SC_OK);
        response.getWriter().write(StaffAssignmentSupport.toTemplateJson(updated));
    }

    private void handleDeactivate(HttpServletRequest request, HttpServletResponse response, Integer id)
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
        Shifttemplate existing = templateDao.find(id);
        if (existing == null) {
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "Shift template not found.");
            return;
        }
        if (existing.isActive() && templateDao.countActive() <= 1) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "LAST_ACTIVE_TEMPLATE:At least one active shift type is required.");
            return;
        }
        Shifttemplate updated = templateDao.deactivate(id);
        try {
            auditDao.record(actor.getStaffId(), "SHIFT_TEMPLATE_DEACTIVATED", "Shift_template",
                    String.valueOf(id), "name=" + existing.getName());
        } catch (RuntimeException exception) {
            log("Shift template deactivated but audit logging failed", exception);
        }
        response.setStatus(HttpServletResponse.SC_OK);
        response.getWriter().write("{\"success\":true,\"template\":"
                + StaffAssignmentSupport.toTemplateJson(updated) + "}");
    }

    private TemplatePayload parseTemplatePayload(HttpServletRequest request, String body, boolean creating) {
        TemplatePayload payload = new TemplatePayload();
        String name = StaffAssignmentSupport.trim(StaffAssignmentSupport.value(request, body, "name"));
        Date startTime = StaffAssignmentSupport.parseTimeOfDay(
                StaffAssignmentSupport.value(request, body, "startTime"));
        Date endTime = StaffAssignmentSupport.parseTimeOfDay(
                StaffAssignmentSupport.value(request, body, "endTime"));
        String sortRaw = StaffAssignmentSupport.trim(StaffAssignmentSupport.value(request, body, "sortOrder"));
        String activeRaw = StaffAssignmentSupport.trim(StaffAssignmentSupport.value(request, body, "isActive"));
        if (name.isEmpty() || name.length() > 50) {
            payload.errorMessage = "name is required and must be at most 50 characters.";
            return payload;
        }
        if (startTime == null || endTime == null) {
            payload.errorMessage = "startTime and endTime are required (HH:mm or HH:mm:ss).";
            return payload;
        }
        boolean crosses = !endTime.after(startTime);
        if (!sortRaw.isEmpty()) {
            try {
                payload.sortOrder = Integer.valueOf(Integer.parseInt(sortRaw));
            } catch (NumberFormatException exception) {
                payload.errorMessage = "sortOrder must be an integer.";
                return payload;
            }
        }
        if (!activeRaw.isEmpty()) {
            payload.isActive = Boolean.valueOf(StaffAssignmentSupport.jsonFlagTrue(activeRaw, true));
        } else if (creating) {
            payload.isActive = Boolean.TRUE;
        }
        payload.name = name;
        payload.startTime = startTime;
        payload.endTime = endTime;
        payload.crossesMidnight = crosses;
        return payload;
    }

    private boolean hoursTaken(Date startTime, Date endTime, boolean crossesMidnight, Integer excludeId) {
        String startKey = StaffAssignmentSupport.formatTime(startTime);
        String endKey = StaffAssignmentSupport.formatTime(endTime);
        List<Shifttemplate> rows = templateDao.list(true);
        for (int i = 0; i < rows.size(); i++) {
            Shifttemplate row = rows.get(i);
            if (excludeId != null && excludeId.equals(row.getShiftTemplateId())) {
                continue;
            }
            if (startKey.equals(StaffAssignmentSupport.formatTime(row.getStartTime()))
                    && endKey.equals(StaffAssignmentSupport.formatTime(row.getEndTime()))
                    && row.crossesMidnight() == crossesMidnight) {
                return true;
            }
        }
        return false;
    }

    private int nextSortOrder() {
        Integer max = templateDao.maxSortOrder();
        return max == null ? 1 : max.intValue() + 1;
    }

    private static final class TemplatePayload {
        String name;
        Date startTime;
        Date endTime;
        boolean crossesMidnight;
        Integer sortOrder;
        Boolean isActive;
        String errorMessage;
    }
}
