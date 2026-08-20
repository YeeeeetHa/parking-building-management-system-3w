package controller.assignment;

import dto.Staff;
import dto.Staffassignment;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Scanner;
import javax.servlet.http.HttpServletRequest;
import utils.HelperUtils;
import utils.JpaFactory;
import utils.SessionManager;

/**
 * Shared helpers for staff-assignment servlets (JSON parse, formatting, auth resolve).
 */
final class StaffAssignmentSupport {

    static final String DATE_PATTERN = "yyyy-MM-dd'T'HH:mm:ss";
    static final String[] DUTY_TYPES = {"ENTRY", "EXIT", "BOTH"};
    static final String[] STATUSES = {"SCHEDULED", "ACTIVE", "COMPLETED", "CANCELLED"};

    private StaffAssignmentSupport() {
    }

    static Staff resolveStaff(SessionManager sessionDao, String token) {
        String staffIdStr = sessionDao.getStaffIdByToken(token);
        if (staffIdStr == null || staffIdStr.isEmpty()) {
            return null;
        }
        try {
            return JpaFactory.getStaffController().findStaff(Integer.parseInt(staffIdStr));
        } catch (Exception ignored) {
            return null;
        }
    }

    static String readBody(HttpServletRequest request) {
        try {
            Scanner scanner = new Scanner(request.getInputStream(), "UTF-8");
            try {
                return scanner.useDelimiter("\\A").hasNext() ? scanner.next() : "";
            } finally {
                scanner.close();
            }
        } catch (Exception exception) {
            return "";
        }
    }

    static String value(HttpServletRequest request, String body, String name) {
        String formValue = request.getParameter(name);
        return trim(formValue).isEmpty() ? trim(extractJsonValue(body, name)) : formValue.trim();
    }

    static String extractJsonValue(String json, String key) {
        if (json == null || json.isEmpty()) {
            return null;
        }
        int keyIndex = json.indexOf('"' + key + '"');
        int colonIndex = keyIndex < 0 ? -1 : json.indexOf(':', keyIndex);
        if (colonIndex < 0) {
            return null;
        }
        int start = colonIndex + 1;
        while (start < json.length() && Character.isWhitespace(json.charAt(start))) {
            start++;
        }
        if (start >= json.length()) {
            return null;
        }
        if (json.charAt(start) == 'n'
                && json.regionMatches(true, start, "null", 0, 4)) {
            return null;
        }
        if (json.charAt(start) == '"') {
            int end = json.indexOf('"', start + 1);
            return end < 0 ? null : json.substring(start + 1, end);
        }
        int end = start;
        while (end < json.length() && ",}".indexOf(json.charAt(end)) < 0) {
            end++;
        }
        return json.substring(start, end).trim();
    }

    static String trim(String value) {
        return value == null ? "" : value.trim();
    }

    static Integer positiveInteger(String value) {
        try {
            int parsed = Integer.parseInt(trim(value));
            return parsed > 0 ? Integer.valueOf(parsed) : null;
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    /** Parses path like {@code /12}, {@code /12/start}, {@code /my}. */
    static String[] pathSegments(String pathInfo) {
        String cleaned = trim(pathInfo);
        if (cleaned.isEmpty() || "/".equals(cleaned)) {
            return new String[0];
        }
        if (cleaned.startsWith("/")) {
            cleaned = cleaned.substring(1);
        }
        if (cleaned.endsWith("/")) {
            cleaned = cleaned.substring(0, cleaned.length() - 1);
        }
        if (cleaned.isEmpty()) {
            return new String[0];
        }
        return cleaned.split("/");
    }

    static Date parseDate(String value) {
        String trimmed = trim(value);
        if (trimmed.isEmpty()) {
            return null;
        }
        String[] patterns = {
            DATE_PATTERN,
            "yyyy-MM-dd'T'HH:mm:ss.SSS",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd'T'HH:mm",
            "yyyy-MM-dd"
        };
        for (String pattern : patterns) {
            try {
                SimpleDateFormat format = new SimpleDateFormat(pattern, Locale.US);
                format.setLenient(false);
                return format.parse(trimmed);
            } catch (ParseException ignored) {
                // try next
            }
        }
        return null;
    }

    static String formatDate(Date value) {
        if (value == null) {
            return "";
        }
        return new SimpleDateFormat(DATE_PATTERN, Locale.US).format(value);
    }

    static boolean isValidDutyType(String dutyType) {
        String upper = trim(dutyType).toUpperCase(Locale.ROOT);
        for (String allowed : DUTY_TYPES) {
            if (allowed.equals(upper)) {
                return true;
            }
        }
        return false;
    }

    static boolean isValidStatusFilter(String status) {
        String upper = trim(status).toUpperCase(Locale.ROOT);
        for (String allowed : STATUSES) {
            if (allowed.equals(upper)) {
                return true;
            }
        }
        return false;
    }

    static boolean isAssignableRole(String role) {
        if (role == null) {
            return false;
        }
        String lower = role.trim().toLowerCase(Locale.ROOT);
        return "staff".equals(lower) || "attendant".equals(lower);
    }

    static boolean isActiveStaff(Staff staff) {
        return staff != null && staff.getStatus() != null
                && "active".equalsIgnoreCase(staff.getStatus().trim());
    }

    static String jsonString(String value) {
        if (value == null) {
            return "null";
        }
        return "\"" + HelperUtils.escapeJson(value) + "\"";
    }

    static String jsonNumber(Integer value) {
        return value == null ? "null" : String.valueOf(value);
    }

    static String toAssignmentJson(Staffassignment a) {
        StringBuilder json = new StringBuilder();
        json.append('{');
        json.append("\"assignmentId\":").append(jsonNumber(a.getAssignmentId())).append(',');

        Staff staff = a.getStaffId();
        json.append("\"staffId\":").append(jsonNumber(staff == null ? null : staff.getStaffId())).append(',');
        json.append("\"staffName\":").append(jsonString(staff == null ? null : staff.getName())).append(',');
        json.append("\"staffRole\":").append(jsonString(staff == null ? null : staff.getRole())).append(',');

        Staff assignedBy = a.getAssignedByStaffId();
        json.append("\"assignedByStaffId\":")
                .append(jsonNumber(assignedBy == null ? null : assignedBy.getStaffId())).append(',');
        json.append("\"assignedByName\":")
                .append(jsonString(assignedBy == null ? null : assignedBy.getName())).append(',');

        Integer buildingId = a.getBuildingId() == null ? null : a.getBuildingId().getBuildingId();
        String buildingCode = a.getBuildingId() == null ? null : a.getBuildingId().getCode();
        String buildingName = a.getBuildingId() == null ? null : a.getBuildingId().getName();
        json.append("\"buildingId\":").append(jsonNumber(buildingId)).append(',');
        json.append("\"buildingCode\":").append(jsonString(buildingCode)).append(',');
        json.append("\"buildingName\":").append(jsonString(buildingName)).append(',');

        Integer floorId = a.getFloorId() == null ? null : a.getFloorId().getFloorId();
        Integer areaId = a.getAreaId() == null ? null : a.getAreaId().getAreaId();
        json.append("\"floorId\":").append(jsonNumber(floorId)).append(',');
        json.append("\"areaId\":").append(jsonNumber(areaId)).append(',');
        json.append("\"dutyType\":").append(jsonString(a.getDutyType())).append(',');
        json.append("\"startAt\":").append(jsonString(formatDate(a.getStartAt()))).append(',');
        json.append("\"endAt\":").append(jsonString(formatDate(a.getEndAt()))).append(',');
        json.append("\"status\":").append(jsonString(a.getStatus())).append(',');
        json.append("\"note\":").append(jsonString(a.getNote()));
        json.append('}');
        return json.toString();
    }
}
