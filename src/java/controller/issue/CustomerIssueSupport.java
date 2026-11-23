package controller.issue;

import dao.StaffJpaController;
import dto.Booking;
import dto.CaseAttachment;
import dto.MonthlyPass;
import dto.Parkingslot;
import dto.Staff;
import dto.SupportCase;
import dto.Ticket;
import utils.CustomerSessionManager;
import utils.JpaFactory;
import utils.JsonResponse;
import utils.SessionManager;

import java.util.List;
import java.util.Locale;
import java.util.Map;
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
        if (request != null) {
            Object attr = request.getAttribute("authenticatedCustomerId");
            if (attr instanceof Integer) {
                return (Integer) attr;
            }
        }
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
            return JpaFactory.get(StaffJpaController.class).findStaff(Integer.parseInt(staffIdStr));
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

    public static Map<String, Object> issueMap(SupportCase issue, Map<String, Object> sessionMap,
            List<CaseAttachment> attachments, String contextPath) {
        Booking resolvedBooking = resolveBooking(issue);
        Map<String, Object> map = JsonResponse.obj(
                "customerIssueId", issue.getCaseId(), "issueType", JsonResponse.str(issue.getCaseType()),
                "description", JsonResponse.str(issue.getContent()), "status", JsonResponse.str(issue.getStatus()),
                "priority", JsonResponse.str(issue.getPriority()), "staffResponse", JsonResponse.str(issue.getStaffResponse()),
                "staffNote", JsonResponse.str(issue.getStaffNote()), "staffAction", JsonResponse.str(issue.getStaffAction()),
                "bookingId", resolvedBooking != null ? resolvedBooking.getBookingId() : null,
                "passId", issue.getPass() != null ? issue.getPass().getPassId() : null,
                "ticketId", issue.getTicket() != null ? issue.getTicket().getTicketId() : null,
                "licensePlate", JsonResponse.str(issuePlate(issue)),
                "customerName", issue.getCustomer() != null ? JsonResponse.str(issue.getCustomer().getName()) : "",
                "createdAt", JsonResponse.fmtDate(issue.getCreatedAt(), DATE_PATTERN),
                "updatedAt", JsonResponse.fmtDate(issue.getUpdatedAt(), DATE_PATTERN),
                "resolvedAt", JsonResponse.fmtDate(issue.getResolvedAt(), DATE_PATTERN));
        if (sessionMap != null) {
            map.put("session", sessionMap);
        }
        map.put("attachments", JsonResponse.mapList(attachments, att -> JsonResponse.obj(
                "attachmentId", att.getAttachmentId(), "fileName", JsonResponse.str(att.getFileName()),
                "filePath", JsonResponse.str(contextPath) + JsonResponse.str(att.getFilePath()),
                "fileType", JsonResponse.str(att.getFileType()), "fileSize", att.getFileSizeBytes())));
        return map;
    }

    /**
     * Builds the embedded session block for the staff queue. The latest
     * ticket is resolved by the caller so this helper stays stateless.
     */
    public static Map<String, Object> sessionMap(SupportCase issue, Ticket latestTicket) {
        Booking booking = resolveBooking(issue);
        if (booking != null) {
            Ticket ticket = issue.getTicket() != null ? issue.getTicket() : latestTicket;
            Parkingslot slot = booking.getSlotId();
            return JsonResponse.obj(
                    "bookingId", booking.getBookingId(),
                    "customerId", booking.getCustomer() == null ? null : booking.getCustomer().getCustomerId(),
                    "accountCustomer", Boolean.valueOf(booking.getCustomer() != null),
                    "ticketId", ticket != null ? ticket.getTicketId() : null,
                    "licensePlate", JsonResponse.str(booking.getLicensePlate()),
                    "slotCode", slot == null ? "" : JsonResponse.str(slot.getSlotCode()),
                    "areaCode", slot == null || slot.getAreaId() == null ? "" : JsonResponse.str(slot.getAreaId().getAreaCode()),
                    "status", JsonResponse.str(booking.getStatus()),
                    "paymentMethod", JsonResponse.str(booking.getPaymentMethod()),
                    "entryTime", JsonResponse.fmtDate(ticket != null ? ticket.getEntryTime() : null, DATE_PATTERN),
                    "expectedCheckOutAt", JsonResponse.fmtDate(ticket != null ? ticket.getExpectedCheckOutAt() : null, DATE_PATTERN),
                    "departureTime", JsonResponse.fmtDate(booking.getDepartureTime(), DATE_PATTERN));
        }
        if (issue.getPass() != null) {
            MonthlyPass pass = issue.getPass();
            return JsonResponse.obj(
                    "passId", pass.getPassId(), "licensePlate", JsonResponse.str(pass.getLicensePlate()),
                    "status", JsonResponse.str(pass.getStatus()),
                    "startDate", JsonResponse.fmtDate(pass.getStartDate(), DATE_PATTERN),
                    "endDate", JsonResponse.fmtDate(pass.getEndDate(), DATE_PATTERN));
        }
        return JsonResponse.obj();
    }

    public static Booking resolveBooking(SupportCase issue) {
        if (issue == null) return null;
        if (issue.getBooking() != null) return issue.getBooking();
        return issue.getTicket() != null ? issue.getTicket().getBooking() : null;
    }

    public static String issuePlate(SupportCase issue) {
        Booking booking = resolveBooking(issue);
        if (booking != null && booking.getLicensePlate() != null) {
            return booking.getLicensePlate();
        }
        if (issue.getTicket() != null && issue.getTicket().getVehicleId() != null
                && issue.getTicket().getVehicleId().getLicensePlate() != null) {
            return issue.getTicket().getVehicleId().getLicensePlate();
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
            return "CRITICAL";
        }
        switch (typeLower) {
            case "vehicle_damage": return "CRITICAL";
            case "forgot_slot":
            case "lost_ticket":
            case "occupied_slot":
            case "cannot_checkout": return "HIGH";
            case "wrong_fee":
            case "facility_problem":
            case "slot_maintenance": return "MEDIUM";
            default:                 return "LOW";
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
        String s = lower(status);
        return "open".equals(s) || "in_progress".equals(s)
                || "resolved".equals(s) || "rejected".equals(s)
                || "closed".equals(s) || "escalated".equals(s);
    }

    public static boolean matchesQuery(SupportCase issue, String q) {
        if (issue.getContent() != null && lower(issue.getContent()).contains(q)) return true;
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
        return trim(formValue).isEmpty() ? trim(JsonResponse.jsonString(body, name)) : formValue.trim();
    }

    /* ── Small string helpers ───────────────────────── */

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
}
