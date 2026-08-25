package controller.assignment;

import dto.Floor;
import dto.Parkingarea;
import dto.Shifttemplate;
import dto.Staff;
import dto.Staffassignment;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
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
        while (end < json.length() && ",}]".indexOf(json.charAt(end)) < 0) {
            end++;
        }
        return json.substring(start, end).trim();
    }

    static List<Integer> extractJsonIntArray(String json, String key) {
        List<Integer> values = new ArrayList<Integer>();
        String raw = extractJsonArrayRaw(json, key);
        if (raw == null) {
            return values;
        }
        String[] parts = raw.split(",");
        for (int i = 0; i < parts.length; i++) {
            Integer parsed = positiveInteger(parts[i].replace("\"", "").trim());
            if (parsed != null) {
                values.add(parsed);
            }
        }
        return values;
    }

    static List<String> extractJsonStringArray(String json, String key) {
        List<String> values = new ArrayList<String>();
        String raw = extractJsonArrayRaw(json, key);
        if (raw == null) {
            return values;
        }
        int i = 0;
        while (i < raw.length()) {
            while (i < raw.length() && (raw.charAt(i) == ',' || Character.isWhitespace(raw.charAt(i)))) {
                i++;
            }
            if (i >= raw.length()) {
                break;
            }
            if (raw.charAt(i) == '"') {
                int end = raw.indexOf('"', i + 1);
                if (end < 0) {
                    break;
                }
                values.add(raw.substring(i + 1, end));
                i = end + 1;
            } else {
                int end = i;
                while (end < raw.length() && raw.charAt(end) != ',') {
                    end++;
                }
                String token = raw.substring(i, end).trim();
                if (!token.isEmpty()) {
                    values.add(token);
                }
                i = end;
            }
        }
        return values;
    }

    private static String extractJsonArrayRaw(String json, String key) {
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
        if (start >= json.length() || json.charAt(start) != '[') {
            return null;
        }
        int end = json.indexOf(']', start);
        if (end < 0) {
            return null;
        }
        return json.substring(start + 1, end).trim();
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

        Floor floor = a.getFloorId();
        Integer floorId = floor == null ? null : floor.getFloorId();
        String floorCode = floor == null ? null : floor.getFloorCode();
        String floorName = floor == null ? null : floor.getName();
        Parkingarea area = a.getAreaId();
        Integer areaId = area == null ? null : area.getAreaId();
        String areaCode = area == null ? null : area.getAreaCode();
        json.append("\"floorId\":").append(jsonNumber(floorId)).append(',');
        json.append("\"floorCode\":").append(jsonString(floorCode)).append(',');
        json.append("\"floorName\":").append(jsonString(floorName)).append(',');
        json.append("\"areaId\":").append(jsonNumber(areaId)).append(',');
        json.append("\"areaCode\":").append(jsonString(areaCode)).append(',');
        Shifttemplate template = a.getShiftTemplateId();
        json.append("\"shiftTemplateId\":").append(jsonNumber(
                template == null ? null : template.getShiftTemplateId())).append(',');
        json.append("\"shiftTemplateName\":").append(jsonString(template == null ? null : template.getName())).append(',');
        json.append("\"crossesMidnight\":").append(assignmentCrossesMidnight(a) ? "true" : "false").append(',');
        json.append("\"dutyType\":").append(jsonString(a.getDutyType())).append(',');
        json.append("\"startAt\":").append(jsonString(formatDate(a.getStartAt()))).append(',');
        json.append("\"endAt\":").append(jsonString(formatDate(a.getEndAt()))).append(',');
        json.append("\"status\":").append(jsonString(a.getStatus())).append(',');
        json.append("\"effectiveStatus\":").append(jsonString(effectiveStatus(a))).append(',');
        json.append("\"note\":").append(jsonString(a.getNote()));
        json.append('}');
        return json.toString();
    }

    static String effectiveStatus(Staffassignment a) {
        if (a == null || a.getStatus() == null) {
            return "WAITING";
        }
        if ("CANCELLED".equalsIgnoreCase(a.getStatus().trim())) {
            return "REMOVED";
        }
        Date start = a.getStartAt();
        Date end = a.getEndAt();
        Date now = new Date();
        if (start != null && now.before(start)) {
            return "WAITING";
        }
        if (end != null && !now.before(end)) {
            return "DONE";
        }
        return "ON_DUTY";
    }

    static boolean assignmentCrossesMidnight(Staffassignment a) {
        if (a == null) {
            return false;
        }
        Shifttemplate template = a.getShiftTemplateId();
        if (template != null) {
            return template.crossesMidnight();
        }
        if (a.getStartAt() == null || a.getEndAt() == null) {
            return false;
        }
        return !formatDateKey(a.getStartAt()).equals(formatDateKey(a.getEndAt()));
    }

    /**
     * Default window for GET /my when from/to are omitted: current ISO week
     * (Mon–Sun) plus one day of padding on each side.
     */
    static Date[] defaultMyRange() {
        Date weekStart = startOfIsoWeek(new Date());
        Date from = startOfDay(addDays(weekStart, -1));
        Date to = startOfDay(addDays(weekStart, 8));
        return new Date[] { from, to };
    }

    static boolean overlapsDay(Staffassignment a, Date day) {
        if (a == null || a.getStartAt() == null || a.getEndAt() == null || day == null) {
            return false;
        }
        Date dayStart = startOfDay(day);
        Date dayEnd = addDays(dayStart, 1);
        return a.getStartAt().before(dayEnd) && a.getEndAt().after(dayStart);
    }

    static Date addDays(Date value, int days) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTime(value);
        calendar.add(Calendar.DATE, days);
        return calendar.getTime();
    }

    static Date combineDateAndTime(Date datePart, String hhmmss) {
        Calendar day = Calendar.getInstance();
        day.setTime(datePart);
        String[] parts = hhmmss.split(":");
        day.set(Calendar.HOUR_OF_DAY, Integer.parseInt(parts[0]));
        day.set(Calendar.MINUTE, Integer.parseInt(parts[1]));
        day.set(Calendar.SECOND, parts.length > 2 ? Integer.parseInt(parts[2]) : 0);
        day.set(Calendar.MILLISECOND, 0);
        return day.getTime();
    }

    static Date startOfDay(Date value) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTime(value);
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        return calendar.getTime();
    }

    /** True when the shift window is already over (endAt is not after now). */
    static boolean shiftHasEnded(Date endAt) {
        return endAt != null && !endAt.after(new Date());
    }

    /** True when the shift has already started (startAt is not after now). */
    static boolean shiftHasStarted(Date startAt) {
        return startAt != null && !startAt.after(new Date());
    }

    /** UPCOMING (now before start), LIVE (in window), or ENDED (now at or after end). */
    static String cellPhase(Date startAt, Date endAt) {
        Date now = new Date();
        if (startAt != null && now.before(startAt)) {
            return "UPCOMING";
        }
        if (endAt == null || !endAt.after(now)) {
            return "ENDED";
        }
        return "LIVE";
    }

    static String formatDateKey(Date value) {
        if (value == null) {
            return "";
        }
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(value);
    }

    static String formatTime(Date value) {
        if (value == null) {
            return "";
        }
        return new SimpleDateFormat("HH:mm:ss", Locale.US).format(value);
    }

    static Date parseTimeOfDay(String value) {
        String trimmed = trim(value);
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() == 5) {
            trimmed = trimmed + ":00";
        }
        try {
            SimpleDateFormat format = new SimpleDateFormat("HH:mm:ss", Locale.US);
            format.setLenient(false);
            return format.parse(trimmed);
        } catch (ParseException ignored) {
            return null;
        }
    }

    static boolean jsonFlagTrue(String value, boolean defaultValue) {
        String trimmed = trim(value);
        if (trimmed.isEmpty()) {
            return defaultValue;
        }
        return "true".equalsIgnoreCase(trimmed) || "1".equals(trimmed);
    }

    static String jsonBoolean(Boolean value) {
        if (value == null) {
            return "null";
        }
        return Boolean.TRUE.equals(value) ? "true" : "false";
    }

    static String toTemplateJson(Shifttemplate t) {
        if (t == null) {
            return "null";
        }
        return appendTemplateFields(new StringBuilder("{"), t).append('}').toString();
    }

    /**
     * Board variant of {@link #toTemplateJson(Shifttemplate)} carrying the hours the
     * shift actually ran during the requested week. A past week keeps showing its own
     * hours after the template is edited; {@code hoursVary} flags a week where the
     * template was changed mid-way and both sets of hours are present.
     */
    static String toBoardTemplateJson(Shifttemplate t, String effectiveStartTime, String effectiveEndTime,
            boolean hoursVary) {
        if (t == null) {
            return "null";
        }
        StringBuilder json = appendTemplateFields(new StringBuilder("{"), t);
        json.append(",\"effectiveStartTime\":").append(jsonString(effectiveStartTime));
        json.append(",\"effectiveEndTime\":").append(jsonString(effectiveEndTime));
        json.append(",\"hoursVary\":").append(hoursVary ? "true" : "false");
        return json.append('}').toString();
    }

    private static StringBuilder appendTemplateFields(StringBuilder json, Shifttemplate t) {
        json.append("\"shiftTemplateId\":").append(jsonNumber(t.getShiftTemplateId())).append(',');
        json.append("\"name\":").append(jsonString(t.getName())).append(',');
        json.append("\"startTime\":").append(jsonString(formatTime(t.getStartTime()))).append(',');
        json.append("\"endTime\":").append(jsonString(formatTime(t.getEndTime()))).append(',');
        json.append("\"crossesMidnight\":").append(jsonBoolean(t.getCrossesMidnight())).append(',');
        json.append("\"sortOrder\":").append(jsonNumber(t.getSortOrder())).append(',');
        json.append("\"isActive\":").append(jsonBoolean(t.getIsActive()));
        return json;
    }

    /**
     * Planned window a template would produce on {@code day}. This is not the window an
     * existing assignment ran for — that lives on the assignment row itself.
     */
    static Date[] rangeFromTemplate(Shifttemplate template, Date day) {
        if (template == null || day == null || template.getStartTime() == null || template.getEndTime() == null) {
            return null;
        }
        Date startDay = startOfDay(day);
        Date startAt = combineDateAndTime(startDay, formatTime(template.getStartTime()));
        Date endAt = combineDateAndTime(startDay, formatTime(template.getEndTime()));
        boolean crosses = template.crossesMidnight() || !endAt.after(startAt);
        if (crosses) {
            endAt = combineDateAndTime(addDays(startDay, 1), formatTime(template.getEndTime()));
        }
        if (!endAt.after(startAt)) {
            return null;
        }
        return new Date[] { startAt, endAt };
    }

    static Date startOfIsoWeek(Date value) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTime(startOfDay(value));
        int day = calendar.get(Calendar.DAY_OF_WEEK);
        int offset = day == Calendar.SUNDAY ? -6 : Calendar.MONDAY - day;
        calendar.add(Calendar.DATE, offset);
        return calendar.getTime();
    }

    static List<Date> eachDay(Date fromInclusive, Date toInclusive) {
        List<Date> days = new ArrayList<Date>();
        if (fromInclusive == null || toInclusive == null) {
            return days;
        }
        Date cursor = startOfDay(fromInclusive);
        Date end = startOfDay(toInclusive);
        while (!cursor.after(end)) {
            days.add(cursor);
            cursor = addDays(cursor, 1);
        }
        return days;
    }

    static boolean sameInstant(Date left, Date right) {
        if (left == null || right == null) {
            return false;
        }
        return Math.abs(left.getTime() - right.getTime()) < 1000L;
    }

    static boolean sameDateKey(Date left, Date right) {
        if (left == null || right == null) {
            return false;
        }
        return formatDateKey(left).equals(formatDateKey(right));
    }

    static boolean isCancelled(Staffassignment assignment) {
        return assignment != null && assignment.getStatus() != null
                && "CANCELLED".equalsIgnoreCase(assignment.getStatus().trim());
    }

    static boolean assignmentMatchesCell(Staffassignment assignment, Integer floorId,
            Integer templateId, Date cellStart, Date cellEnd) {
        if (assignment == null || floorId == null || templateId == null || cellStart == null || cellEnd == null) {
            return false;
        }
        if (isCancelled(assignment)) {
            return false;
        }
        Floor floor = assignment.getFloorId();
        if (floor == null || floor.getFloorId() == null || !floorId.equals(floor.getFloorId())) {
            return false;
        }
        Shifttemplate linked = assignment.getShiftTemplateId();
        if (linked != null && linked.getShiftTemplateId() != null) {
            return templateId.equals(linked.getShiftTemplateId())
                    && sameDateKey(assignment.getStartAt(), cellStart);
        }
        return sameInstant(assignment.getStartAt(), cellStart)
                && sameInstant(assignment.getEndAt(), cellEnd);
    }

    static String conflictDetail(Staffassignment assignment) {
        if (assignment == null) {
            return "";
        }
        String floorCode = assignment.getFloorId() == null ? null : assignment.getFloorId().getFloorCode();
        Shifttemplate template = assignment.getShiftTemplateId();
        String shiftName = template == null ? null : template.getName();
        if (floorCode != null && shiftName != null) {
            return floorCode + " " + shiftName;
        }
        if (floorCode != null) {
            return floorCode + " " + formatDate(assignment.getStartAt());
        }
        if (shiftName != null) {
            return shiftName;
        }
        return formatDate(assignment.getStartAt());
    }
}
