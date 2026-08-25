package controller.issue;

import dto.Booking;
import dto.Customerissue;
import dto.IssueAttachment;
import dto.MonthlyPass;
import dto.Parkingslot;
import dto.Staff;
import dto.Ticket;
import utils.CustomerSessionManager;
import utils.JpaFactory;
import utils.SessionManager;

import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Scanner;

import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;

/**
 * Small, stateless helpers shared by the customer-issue servlets.
 *
 * <p>This is a plain utility class (not a servlet base) — every controller
 * stays self-contained and performs a single action of a single API. The
 * helpers here only cover repeated formatting, parsing and validation so the
 * controllers stay short and readable.</p>
 */
public final class CustomerIssueSupport {

    public static final String DATE_PATTERN = "yyyy-MM-dd'T'HH:mm:ss";

    /** Allowed operational issue types. */
    public static final String[] ISSUE_TYPES = {
        "forgot_slot", "lost_ticket", "vehicle_damage", "wrong_fee",
        "occupied_slot", "facility_problem", "other",
        "cannot_checkout", "slot_maintenance"
    };

    private CustomerIssueSupport() {
    }

    /* ── Auth resolution ────────────────────────────── */

    /**
     * Resolves the signed-in customer ID from the Bearer header or the
     * {@code SP_CUST_AUTH} cookie.
     */
    public static Integer resolveCustomerId(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7).trim();
            if (!token.isEmpty()) {
                Integer customerId = CustomerSessionManager.getInstance().getCustomerIdByToken(token);
                if (customerId != null) return customerId;
            }
        }
        String cookie = readCookie(request, "SP_CUST_AUTH");
        if (cookie != null && !cookie.isEmpty()) {
            Integer customerId = CustomerSessionManager.getInstance().getCustomerIdByToken(cookie);
            if (customerId != null) return customerId;
        }
        return null;
    }

    /** Resolves the staff member for a validated staff token. */
    public static Staff resolveStaff(SessionManager sessionDao, String token) {
        String staffIdStr = sessionDao.getStaffIdByToken(token);
        if (staffIdStr == null || staffIdStr.isEmpty()) return null;
        try {
            return JpaFactory.getStaffController().findStaff(Integer.parseInt(staffIdStr));
        } catch (Exception ignored) {
            return null;
        }
    }

    private static String readCookie(HttpServletRequest request, String name) {
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if (name.equals(cookie.getName())) return cookie.getValue();
            }
        }
        return null;
    }

    /* ── JSON serialization ─────────────────────────── */

    public static void appendIssueJson(StringBuilder json, Customerissue issue, String sessionJson) {
        appendIssueJson(json, issue, sessionJson, null, "");
    }

    public static void appendIssueJson(StringBuilder json, Customerissue issue, String sessionJson,
                                       List<IssueAttachment> attachments, String contextPath) {
        json.append('{');
        json.append("\"customerIssueId\":").append(n(issue.getCustomerIssueId())).append(',');
        json.append("\"issueType\":\"").append(escape(issue.getIssueType())).append("\",");
        json.append("\"description\":\"").append(escape(issue.getDescription())).append("\",");
        json.append("\"status\":\"").append(escape(issue.getStatus())).append("\",");
        json.append("\"priority\":\"").append(escape(issue.getPriority())).append("\",");
        json.append("\"staffResponse\":\"").append(escape(issue.getStaffResponse())).append("\",");
        json.append("\"staffNote\":\"").append(escape(issue.getStaffNote())).append("\",");
        json.append("\"staffAction\":\"").append(escape(issue.getStaffAction())).append("\",");
        json.append("\"bookingId\":").append(issue.getBooking() != null ? issue.getBooking().getBookingId() : null).append(',');
        json.append("\"passId\":").append(issue.getPass() != null ? issue.getPass().getPassId() : null).append(',');
        json.append("\"ticketId\":").append(issue.getTicket() != null ? issue.getTicket().getTicketId() : null).append(',');
        json.append("\"licensePlate\":\"").append(escape(issuePlate(issue))).append("\",");
        json.append("\"customerName\":\"").append(escape(issue.getCustomer() != null ? issue.getCustomer().getName() : "")).append("\",");
        json.append("\"createdAt\":\"").append(formatDate(issue.getCreatedAt())).append("\",");
        json.append("\"updatedAt\":\"").append(formatDate(issue.getUpdatedAt())).append("\",");
        json.append("\"resolvedAt\":\"").append(formatDate(issue.getResolvedAt())).append("\"");
        if (sessionJson != null) {
            json.append(",\"session\":").append(sessionJson);
        }
        json.append(",\"attachments\":[");
        if (attachments != null) {
            boolean first = true;
            for (IssueAttachment attachment : attachments) {
                if (!first) json.append(',');
                first = false;
                json.append("{\"attachmentId\":").append(n(attachment.getAttachmentId()))
                    .append(",\"fileName\":\"").append(escape(attachment.getFileName()))
                    .append("\",\"filePath\":\"").append(escape(contextPath + attachment.getFilePath()))
                    .append("\",\"fileType\":\"").append(escape(attachment.getFileType()))
                    .append("\",\"fileSize\":").append(attachment.getFileSize())
                    .append('}');
            }
        }
        json.append(']');
        json.append('}');
    }

    /**
     * Builds the embedded session block for the staff queue. The latest
     * ticket is resolved by the caller so this helper stays stateless.
     */
    public static String buildSessionJson(Customerissue issue, Ticket latestTicket) {
        StringBuilder session = new StringBuilder("{");
        Integer bookingId = issue.getBooking() != null ? issue.getBooking().getBookingId() : null;
        if (bookingId != null) {
            Booking booking = issue.getBooking();
            Ticket ticket = issue.getTicket() != null ? issue.getTicket() : latestTicket;
            session.append("\"bookingId\":").append(bookingId).append(',');
            session.append("\"customerId\":")
                    .append(booking.getCustomer() == null ? "null" : booking.getCustomer().getCustomerId())
                    .append(',');
            session.append("\"accountCustomer\":").append(booking.getCustomer() != null).append(',');
            session.append("\"ticketId\":").append(ticket != null ? ticket.getTicketId() : null).append(',');
            session.append("\"licensePlate\":\"").append(escape(booking.getLicensePlate())).append("\",");
            Parkingslot slot = booking.getSlotId();
            session.append("\"slotCode\":\"").append(escape(slot == null ? "" : slot.getSlotCode())).append("\",");
            session.append("\"areaCode\":\"").append(escape(slot == null || slot.getAreaId() == null ? "" : slot.getAreaId().getAreaCode())).append("\",");
            session.append("\"status\":\"").append(escape(booking.getStatus())).append("\",");
            session.append("\"paymentMethod\":\"").append(escape(booking.getPaymentMethod())).append("\",");
            session.append("\"entryTime\":\"").append(formatDate(ticket != null ? ticket.getEntryTime() : null)).append("\",");
            session.append("\"expectedCheckOutAt\":\"").append(formatDate(ticket != null ? ticket.getExpectedCheckOutAt() : null)).append("\",");
            session.append("\"departureTime\":\"").append(formatDate(booking.getDepartureTime())).append("\"");
        } else if (issue.getPass() != null) {
            MonthlyPass pass = issue.getPass();
            session.append("\"passId\":").append(pass.getPassId()).append(',');
            session.append("\"licensePlate\":\"").append(escape(pass.getLicensePlate())).append("\",");
            session.append("\"status\":\"").append(escape(pass.getStatus())).append("\",");
            session.append("\"startDate\":\"").append(formatDate(pass.getStartDate())).append("\",");
            session.append("\"endDate\":\"").append(formatDate(pass.getEndDate())).append("\"");
        }
        session.append('}');
        return session.toString();
    }

    public static String issuePlate(Customerissue issue) {
        if (issue.getBooking() != null && issue.getBooking().getLicensePlate() != null) {
            return issue.getBooking().getLicensePlate();
        }
        if (issue.getPass() != null && issue.getPass().getLicensePlate() != null) {
            return issue.getPass().getLicensePlate();
        }
        return "";
    }

    /* ── Priority computation ───────────────────────── */

    public static String computePriority(String issueType, String description) {
        String typeLower = lower(issueType);
        String contentLower = lower(description);
        String combined = typeLower + " " + contentLower;
        if (matchesAny(combined, "fire", "explosion", "accident", "injured", "bleeding",
                "emergency", "collision", "death", "trapped")) {
            return "critical";
        }
        switch (typeLower) {
            case "vehicle_damage": return "critical";
            case "forgot_slot":
            case "lost_ticket":
            case "occupied_slot":
            case "cannot_checkout": return "high";
            case "wrong_fee":
            case "facility_problem":
            case "slot_maintenance": return "medium";
            default:                 return "low";
        }
    }

    public static boolean matchesAny(String text, String... keywords) {
        for (String kw : keywords) {
            if (text.contains(kw)) return true;
        }
        return false;
    }

    /* ── Validation helpers ─────────────────────────── */

    public static boolean isAllowedIssueType(String issueType) {
        for (String allowed : ISSUE_TYPES) {
            if (allowed.equals(lower(issueType))) return true;
        }
        return false;
    }

    public static boolean isAllowedStatus(String status) {
        return "open".equals(status) || "in_progress".equals(status)
                || "resolved".equals(status) || "rejected".equals(status)
                || "closed".equals(status) || "escalated".equals(status);
    }

    public static boolean matchesQuery(Customerissue issue, String q) {
        if (issue.getDescription() != null && lower(issue.getDescription()).contains(q)) return true;
        if (issue.getCustomer() != null && issue.getCustomer().getName() != null
                && lower(issue.getCustomer().getName()).contains(q)) return true;
        String plate = issuePlate(issue);
        return !plate.isEmpty() && lower(plate).contains(q);
    }

    /* ── Parsing / body helpers ─────────────────────── */

    /**
     * Parses a single non-negative ID out of a path such as {@code "/12"}.
     * Zero is tolerated so issues created while the identity was mis-seeded
     * at 0 (see the seed script's reseed note) remain actionable in the UI.
     */
    public static Integer parseId(String pathInfo) {
        String cleaned = trim(pathInfo);
        if (cleaned.startsWith("/")) cleaned = cleaned.substring(1);
        if (cleaned.contains("/")) return null;
        try {
            int parsed = Integer.parseInt(cleaned);
            return parsed >= 0 ? Integer.valueOf(parsed) : null;
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    public static Integer positiveInteger(String value) {
        try {
            int parsed = Integer.parseInt(trim(value));
            return parsed > 0 ? Integer.valueOf(parsed) : null;
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    public static BigDecimal decimal(String value) {
        try {
            return trim(value).isEmpty() ? null : new BigDecimal(trim(value));
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    public static String readBody(HttpServletRequest request) {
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

    /** Reads a value from a form parameter first, then from the JSON body. */
    public static String value(HttpServletRequest request, String body, String name) {
        String formValue = request.getParameter(name);
        return trim(formValue).isEmpty() ? trim(extractJsonValue(body, name)) : formValue.trim();
    }

    private static String extractJsonValue(String json, String key) {
        if (json == null || json.isEmpty()) return null;
        int keyIndex = json.indexOf('"' + key + '"');
        int colonIndex = keyIndex < 0 ? -1 : json.indexOf(':', keyIndex);
        if (colonIndex < 0) return null;
        int start = colonIndex + 1;
        while (start < json.length() && Character.isWhitespace(json.charAt(start))) start++;
        if (start >= json.length()) return null;
        if (json.charAt(start) == '"') {
            int end = json.indexOf('"', start + 1);
            return end < 0 ? null : json.substring(start + 1, end);
        }
        int end = start;
        while (end < json.length() && ",}".indexOf(json.charAt(end)) < 0) end++;
        return json.substring(start, end).trim();
    }

    /* ── Small string/date helpers ──────────────────── */

    public static String formatDate(Date value) {
        return value == null ? "" : new SimpleDateFormat(DATE_PATTERN).format(value);
    }

    public static String trim(String value) {
        return value == null ? "" : value.trim();
    }

    public static String lower(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT);
    }

    public static String emptyToNull(String value) {
        String trimmed = trim(value);
        return trimmed.isEmpty() ? null : trimmed;
    }

    public static String escape(String value) {
        return trim(value).replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "\\r");
    }

    public static String n(Integer value) {
        return value == null ? "null" : String.valueOf(value);
    }
}
