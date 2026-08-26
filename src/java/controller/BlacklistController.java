package controller;

import dao.BlacklistJpaController;
import dao.BlacklistJpaController.BlacklistException;
import dao.BlacklistJpaController.BlacklistRecord;
import dao.BlacklistJpaController.BlacklistReportRecord;
import dao.OverstayDebtJpaController;
import dto.OverstayDebt;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.List;
import java.util.Locale;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import javax.persistence.EntityManager;
import service.OverstayDebtService;
import service.OverstayDebtService.SettlementResult;
import utils.AuthUtils;
import utils.DebtPaymentInstructions;
import utils.GmailNotifier;
import utils.InputValidator;
import utils.JpaFactory;
import utils.SessionManager;

/**
 * Parking blacklist API. Gate staff submit reports; managers and admins review
 * them and own all mutations of the effective blacklist.
 */
@WebServlet(name = "BlacklistController", urlPatterns = { "/api/v1/blacklist", "/api/v1/blacklist/*" })
public class BlacklistController extends HttpServlet {

    private final ConcurrentHashMap<Integer, String> noShowEmailMap = new ConcurrentHashMap<>();
    private final AtomicInteger noShowIdCounter = new AtomicInteger(-1000);
    private static final String DATE_PATTERN = "yyyy-MM-dd'T'HH:mm:ss";
    private final SessionManager sessions = new SessionManager(JpaFactory.getStaffController());
    private final BlacklistJpaController blacklist = JpaFactory.getBlacklistController();
    private final OverstayDebtJpaController debts = JpaFactory.getOverstayDebtController();
    private final OverstayDebtService debtService = new OverstayDebtService(
            debts, JpaFactory.getBlacklistController());

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");
        response.setStatus(HttpServletResponse.SC_OK);
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        AuthContext auth = authenticate(request, response);
        if (auth == null) {
            return;
        }
        try {
            if ("/reports".equals(request.getPathInfo())) {
                List<BlacklistReportRecord> reports = "staff".equalsIgnoreCase(auth.role)
                        ? blacklist.findReports(auth.staffId)
                        : blacklist.findReports(null);
                StringBuilder reportJson = new StringBuilder("{\"success\":true,\"reports\":[");
                for (int index = 0; index < reports.size(); index++) {
                    if (index > 0) reportJson.append(',');
                    appendReport(reportJson, reports.get(index));
                }
                response.getWriter().write(reportJson.append("]}").toString());
                return;
            }
            List<BlacklistRecord> records = blacklist.findAll();
            List<OverstayDebt> outstandingDebts = debts.findOutstanding();
            
            // Fetch no-show restricted customers dynamically
            int noShowLimit = 3;
            int windowDays = 30;
            try {
                String limitStr = JpaFactory.getSystemConfigController().getValue("NO_SHOW_LIMIT");
                if (limitStr != null) noShowLimit = Math.max(0, Integer.parseInt(limitStr.trim()));
                String windowStr = JpaFactory.getSystemConfigController().getValue("NO_SHOW_WINDOW_DAYS");
                if (windowStr != null) windowDays = Math.max(1, Integer.parseInt(windowStr.trim()));
            } catch (Exception ignored) {}

            java.util.Date sinceDate = new java.util.Date(System.currentTimeMillis() - windowDays * 24L * 60L * 60L * 1000L);
            EntityManager em = JpaFactory.getEntityManagerFactory().createEntityManager();
            List<Object[]> noShows = null;
            try {
                String sql = "SELECT b.customer_email, COALESCE(c.name, 'Guest Customer') as customer_name, "
                        + "COUNT(b.booking_id) as cnt, MAX(b.target_time) as last_time "
                        + "FROM dbo.Booking b "
                        + "LEFT JOIN dbo.Customer c ON LOWER(c.email) = LOWER(b.customer_email) "
                        + "WHERE b.status = 'expired' AND b.cancellation_reason LIKE 'No-show:%' "
                        + "AND b.target_time >= ? "
                        + "GROUP BY b.customer_email, c.name "
                        + "HAVING COUNT(b.booking_id) >= ?";
                noShows = em.createNativeQuery(sql)
                        .setParameter(1, sinceDate)
                        .setParameter(2, noShowLimit)
                        .getResultList();
            } catch (Exception ex) {
                log("Unable to load no-show restrictions", ex);
            } finally {
                em.close();
            }

            StringBuilder json = new StringBuilder("{\"success\":true,\"entries\":[");
            int recordCount = 0;
            for (int index = 0; index < records.size(); index++) {
                if (recordCount > 0) json.append(',');
                appendRecord(json, records.get(index));
                recordCount++;
            }
            if (noShows != null) {
                for (Object[] row : noShows) {
                    if (recordCount > 0) json.append(',');
                    String email = (String) row[0];
                    String name = (String) row[1];
                    Number cnt = (Number) row[2];
                    java.util.Date lastTime = (java.util.Date) row[3];
                    
                    int currentId = noShowIdCounter.decrementAndGet();
                    if (currentId < -10000) {
                        noShowIdCounter.set(-1000);
                        currentId = -1000;
                    }
                    noShowEmailMap.put(Integer.valueOf(currentId), email);

                    json.append('{').append("\"blacklistId\":").append(currentId).append(',');
                    appendString(json, "customerName", name).append(',');
                    appendString(json, "email", email).append(',');
                    appendString(json, "licensePlate", null).append(',');
                    appendString(json, "reason", "Restricted due to " + cnt + " no-shows in the last " + windowDays + " days").append(',');
                    json.append("\"createdByStaffId\":null,");
                    appendString(json, "createdByName", "System Scheduler").append(',');
                    appendString(json, "createdAt", formatDate(lastTime)).append(',');
                    json.append("\"updatedByStaffId\":null,");
                    appendString(json, "updatedByName", null).append(',');
                    appendString(json, "updatedAt", null).append(',');
                    appendString(json, "entryType", "MANUAL").append(',');
                    json.append("\"sourceDebtId\":null");
                    json.append('}');
                    recordCount++;
                }
            }
            json.append("],\"debts\":[");
            for (int index = 0; index < outstandingDebts.size(); index++) {
                if (index > 0) json.append(',');
                appendDebt(json, outstandingDebts.get(index));
            }
            response.getWriter().write(json.append("]}").toString());
        } catch (RuntimeException exception) {
            log("Unable to load blacklist", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "SYSTEM_UNAVAILABLE", "Unable to load the blacklist.");
        }
    }

    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        request.setCharacterEncoding("UTF-8");
        AuthContext auth = authenticate(request, response);
        if (auth == null) return;
        if (!requireReviewer(auth, response)) return;
        handleUpdate(request, response, auth.staffId);
    }

    @Override
    protected void doDelete(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        AuthContext auth = authenticate(request, response);
        if (auth == null) return;
        if (!requireReviewer(auth, response)) return;
        String action = request.getPathInfo();
        if (action != null && (action.startsWith("/debt/") || action.startsWith("/overstay-debt/"))) {
            handleDeleteDebt(request, response, auth.staffId);
        } else {
            handleDelete(request, response, auth.staffId);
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

        String action = request.getPathInfo();
        if (action == null || action.isEmpty() || "/".equals(action)) {
            if (!requireReviewer(auth, response)) return;
            handleCreate(request, response, auth.staffId);
        } else if ("/update".equals(action) || (action != null && action.matches("^/\\d+$"))) {
            if (!requireReviewer(auth, response)) return;
            handleUpdate(request, response, auth.staffId);
        } else if ("/delete".equals(action) || (action != null && action.matches("^/delete/\\d+$"))) {
            if (!requireReviewer(auth, response)) return;
            handleDelete(request, response, auth.staffId);
        } else if ("/debt/delete".equals(action) || (action != null && action.matches("^/debt/delete/\\d+$"))) {
            if (!requireReviewer(auth, response)) return;
            handleDeleteDebt(request, response, auth.staffId);
        } else if ("/debt/payment-request".equals(action)) {
            handleSendDebtPaymentRequest(request, response, auth.staffId);
        } else if ("/reports".equals(action)) {
            handleCreateReport(request, response, auth.staffId);
        } else if ("/reports/review".equals(action) || (action != null && action.matches("^/reports/\\d+/review$"))) {
            if (!requireReviewer(auth, response)) return;
            handleReviewReport(request, response, auth.staffId);
        } else {
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "NOT_FOUND", "Endpoint not found.");
        }
    }

    private void handleCreateReport(HttpServletRequest request, HttpServletResponse response, int staffId)
            throws IOException {
        if (!validateReport(request, response)) {
            return;
        }
        Integer bookingId = trim(request.getParameter("bookingId")) == null
                ? null : parsePositiveId(request.getParameter("bookingId"));
        if (trim(request.getParameter("bookingId")) != null && bookingId == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "INVALID_BOOKING_ID",
                    "Booking ID must be a positive number.");
            return;
        }
        try {
            BlacklistReportRecord report = blacklist.createReport(
                    request.getParameter("customerName"), request.getParameter("email"),
                    request.getParameter("licensePlate"), request.getParameter("reason"),
                    request.getParameter("evidenceUrl"), bookingId, staffId);
            response.setStatus(HttpServletResponse.SC_CREATED);
            StringBuilder json = new StringBuilder(
                    "{\"success\":true,\"message\":\"Violation report submitted for review.\",\"report\":");
            appendReport(json, report);
            response.getWriter().write(json.append('}').toString());
        } catch (BlacklistException exception) {
            writeBlacklistError(response, exception);
        } catch (RuntimeException exception) {
            log("Unable to create blacklist report", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "SYSTEM_UNAVAILABLE", "Unable to submit this blacklist report.");
        }
    }

    private void handleReviewReport(HttpServletRequest request, HttpServletResponse response, int staffId)
            throws IOException {
        Integer reportId = parsePositiveId(request.getParameter("reportId"));
        if (reportId == null && request.getPathInfo() != null) {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("^/reports/(\\d+)/review$").matcher(request.getPathInfo());
            if (m.find()) {
                reportId = parsePositiveId(m.group(1));
            }
        }
        String decision = trim(request.getParameter("decision"));
        String reviewNote = trim(request.getParameter("reviewNote"));
        if (reportId == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "INVALID_REPORT_ID",
                    "Invalid blacklist report ID.");
            return;
        }
        if (!"APPROVE".equalsIgnoreCase(decision) && !"REJECT".equalsIgnoreCase(decision)) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "INVALID_DECISION",
                    "Decision must be APPROVE or REJECT.");
            return;
        }
        if ("REJECT".equalsIgnoreCase(decision) && reviewNote == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "REVIEW_NOTE_REQUIRED",
                    "A rejection reason is required.");
            return;
        }
        if (reviewNote != null && reviewNote.length() > 1000) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "INVALID_REVIEW_NOTE",
                    "Review note must be 1,000 characters or fewer.");
            return;
        }
        try {
            boolean approve = "APPROVE".equalsIgnoreCase(decision);
            BlacklistReportRecord report = blacklist.reviewReport(
                    reportId.intValue(), approve, reviewNote, staffId);
            StringBuilder json = new StringBuilder("{\"success\":true,\"message\":\"")
                    .append(approve ? "Report approved and blacklist enforced."
                            : "Report rejected without changing the blacklist.")
                    .append("\",\"report\":");
            appendReport(json, report);
            response.getWriter().write(json.append('}').toString());
        } catch (BlacklistException exception) {
            writeBlacklistError(response, exception);
        } catch (RuntimeException exception) {
            log("Unable to review blacklist report", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "SYSTEM_UNAVAILABLE", "Unable to review this blacklist report.");
        }
    }

    private void handleCreate(HttpServletRequest request, HttpServletResponse response, int staffId)
            throws IOException {
        if (!validate(request, response)) {
            return;
        }
        try {
            BlacklistRecord record = blacklist.create(request.getParameter("customerName"),
                    request.getParameter("email"), request.getParameter("licensePlate"),
                    request.getParameter("reason"), staffId);
            response.setStatus(HttpServletResponse.SC_CREATED);
            StringBuilder json = new StringBuilder("{\"success\":true,\"message\":\"Customer added to blacklist.\",\"entry\":");
            appendRecord(json, record);
            response.getWriter().write(json.append('}').toString());
        } catch (BlacklistException exception) {
            writeBlacklistError(response, exception);
        } catch (RuntimeException exception) {
            log("Unable to create blacklist entry", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "SYSTEM_UNAVAILABLE", "Unable to add this customer to the blacklist.");
        }
    }

    private void handleUpdate(HttpServletRequest request, HttpServletResponse response, int staffId)
            throws IOException {
        Integer blacklistId = parsePositiveId(request.getParameter("blacklistId"));
        if (blacklistId == null && request.getPathInfo() != null) {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("^/(\\d+)$").matcher(request.getPathInfo());
            if (m.find()) {
                blacklistId = parsePositiveId(m.group(1));
            }
        }
        if (blacklistId == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "INVALID_ID", "Invalid blacklist ID.");
            return;
        }
        if (!validate(request, response)) {
            return;
        }
        try {
            BlacklistRecord record = blacklist.update(blacklistId.intValue(),
                    request.getParameter("customerName"), request.getParameter("email"),
                    request.getParameter("licensePlate"), request.getParameter("reason"), staffId);
            StringBuilder json = new StringBuilder("{\"success\":true,\"message\":\"Blacklist entry updated.\",\"entry\":");
            appendRecord(json, record);
            response.getWriter().write(json.append('}').toString());
        } catch (BlacklistException exception) {
            writeBlacklistError(response, exception);
        } catch (RuntimeException exception) {
            log("Unable to update blacklist entry", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "SYSTEM_UNAVAILABLE", "Unable to update this blacklist entry.");
        }
    }

    private void handleDelete(HttpServletRequest request, HttpServletResponse response, int staffId)
            throws IOException {
        String rawId = request.getParameter("blacklistId");
        if (rawId == null && request.getPathInfo() != null) {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("^/(?:delete/)?(-?\\d+)$").matcher(request.getPathInfo());
            if (m.find()) {
                rawId = m.group(1);
            }
        }
        Integer blacklistId = null;
        try {
            blacklistId = Integer.parseInt(rawId);
        } catch (Exception ignored) {}

        if (blacklistId == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "INVALID_ID", "Invalid blacklist ID.");
            return;
        }

        if (blacklistId.intValue() < 0) {
            String email = noShowEmailMap.get(blacklistId);
            if (email != null) {
                EntityManager em = JpaFactory.getEntityManagerFactory().createEntityManager();
                try {
                    em.getTransaction().begin();
                    em.createNativeQuery(
                            "UPDATE dbo.Booking SET cancellation_reason = 'Cleared no-show' "
                            + "WHERE LOWER(customer_email) = LOWER(?) AND LOWER(status) = 'expired' "
                            + "AND cancellation_reason LIKE 'No-show:%'")
                            .setParameter(1, email)
                            .executeUpdate();
                    em.getTransaction().commit();
                    response.getWriter().write("{\"success\":true,\"message\":\"No-show restrictions cleared.\"}");
                    return;
                } catch (Exception ex) {
                    if (em.getTransaction().isActive()) em.getTransaction().rollback();
                    log("Failed to clear no-show restriction", ex);
                    writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "SYSTEM_UNAVAILABLE", "Failed to clear restriction.");
                    return;
                } finally {
                    em.close();
                }
            } else {
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "NOT_FOUND", "Restriction not found or expired.");
                return;
            }
        }

        try {
            if (!blacklist.delete(blacklistId.intValue(), staffId)) {
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "NOT_FOUND",
                        "Blacklist entry was not found.");
                return;
            }
            response.getWriter().write("{\"success\":true,\"message\":\"Customer removed from blacklist.\"}");
        } catch (RuntimeException exception) {
            log("Unable to delete blacklist entry", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "SYSTEM_UNAVAILABLE", "Unable to remove this blacklist entry.");
        }
    }

    private boolean validate(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String name = trim(request.getParameter("customerName"));
        String email = trim(request.getParameter("email"));
        String plate = trim(request.getParameter("licensePlate"));
        String reason = trim(request.getParameter("reason"));
        if (name == null || name.length() > 100 || !InputValidator.isValidVietnameseName(name)) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "INVALID_NAME",
                    "Enter a valid customer name.");
            return false;
        }
        if (email == null && plate == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "IDENTIFIER_REQUIRED",
                    "Enter at least an email address or a license plate.");
            return false;
        }
        if (email != null && (email.length() > 255 || !email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$"))) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "INVALID_EMAIL",
                    "Enter a valid email address.");
            return false;
        }
        if (plate != null && (plate.length() > 20 || !InputValidator.isValidLicensePlate(plate))) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "INVALID_LICENSE_PLATE",
                    "Enter a valid Vietnamese license plate.");
            return false;
        }
        if (reason != null && reason.length() > 1000) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "INVALID_REASON",
                    "Reason must be 1,000 characters or fewer.");
            return false;
        }
        return true;
    }

    private boolean validateReport(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (!validate(request, response)) {
            return false;
        }
        String reason = trim(request.getParameter("reason"));
        String evidenceUrl = trim(request.getParameter("evidenceUrl"));
        if (reason == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "REASON_REQUIRED",
                    "A violation reason is required.");
            return false;
        }
        if (evidenceUrl != null && (evidenceUrl.length() > 2000
                || !evidenceUrl.matches("(?i)^https?://[^\\s]+$"))) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "INVALID_EVIDENCE_URL",
                    "Evidence must be a valid HTTP or HTTPS URL no longer than 2,000 characters.");
            return false;
        }
        return true;
    }

    private AuthContext authenticate(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String token = AuthUtils.requireRole(request, response, sessions,
                "admin", "manager", "staff", "attendant");
        if (token == null) {
            return null;
        }
        try {
            int staffId = Integer.parseInt(sessions.getStaffIdByToken(token));
            String role = sessions.getRoleByToken(token);
            return new AuthContext(staffId, role == null ? "" : role.trim().toLowerCase(Locale.ROOT));
        } catch (RuntimeException exception) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "UNAUTHORIZED", "Invalid staff session.");
            return null;
        }
    }

    private boolean requireReviewer(AuthContext auth, HttpServletResponse response) throws IOException {
        if (auth.canReview()) {
            return true;
        }
        writeError(response, HttpServletResponse.SC_FORBIDDEN, "REVIEWER_REQUIRED",
                "Only managers or administrators may view violation requests or change the effective blacklist.");
        return false;
    }

    private void handleDeleteDebt(HttpServletRequest request, HttpServletResponse response, int staffId)
            throws IOException {
        Integer debtId = parsePositiveId(request.getParameter("debtId"));
        if (debtId == null && request.getPathInfo() != null) {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("^/(?:(?:overstay-)?debt/(?:delete/)?)?(\\d+)$").matcher(request.getPathInfo());
            if (m.find()) {
                debtId = parsePositiveId(m.group(1));
            }
        }
        if (debtId == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "INVALID_DEBT_ID",
                    "Invalid debt ID.");
            return;
        }
        try {
            SettlementResult result = debtService.cancel(debtId.intValue());
            if (!result.isSettled()) {
                writeError(response, HttpServletResponse.SC_CONFLICT, "DEBT_NOT_PAYABLE",
                        "This debt was not found or is no longer active.");
                return;
            }
            try {
                JpaFactory.getAuditlogController().record(Integer.valueOf(staffId),
                        "OVERSTAY_DEBT_CANCELLED_BY_STAFF", "OverstayDebt",
                        String.valueOf(debtId), "Financial blacklist removed="
                                + result.isBlacklistRemoved());
            } catch (RuntimeException auditException) {
                log("Unable to record debt cancellation audit", auditException);
            }
            response.getWriter().write("{\"success\":true,\"message\":\"Debt cancelled and financial blacklist removed.\","
                    + "\"debtId\":" + debtId + ",\"status\":\"CANCELLED\",\"blacklistRemoved\":"
                    + result.isBlacklistRemoved() + "}");
        } catch (RuntimeException exception) {
            log("Unable to delete financial debt", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "SYSTEM_UNAVAILABLE", "Unable to cancel this debt and remove its blacklist restriction.");
        }
    }

    private void handleSendDebtPaymentRequest(HttpServletRequest request,
            HttpServletResponse response, int staffId) throws IOException {
        Integer debtId = parsePositiveId(request.getParameter("debtId"));
        if (debtId == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "INVALID_DEBT_ID",
                    "Invalid debt ID.");
            return;
        }
        try {
            OverstayDebt debt = debts.findById(debtId.intValue());
            if (debt == null) {
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "DEBT_NOT_FOUND",
                        "Debt was not found.");
                return;
            }
            if (!DebtPaymentInstructions.isEligible(debt)) {
                writeError(response, HttpServletResponse.SC_CONFLICT, "PAYMENT_REQUEST_NOT_ELIGIBLE",
                        "Payment requests are available only for active debts with a valid email address.");
                return;
            }
            if (!GmailNotifier.sendGuestDebtPaymentRequest(debt)) {
                writeError(response, HttpServletResponse.SC_BAD_GATEWAY, "EMAIL_DELIVERY_FAILED",
                        "Unable to deliver the payment request email. Check the SMTP configuration and try again.");
                return;
            }
            try {
                JpaFactory.getAuditlogController().record(Integer.valueOf(staffId),
                        "GUEST_DEBT_PAYMENT_REQUEST_SENT", "OverstayDebt", String.valueOf(debtId),
                        "recipient=" + debt.getCustomerEmail() + "; reference="
                                + DebtPaymentInstructions.reference(debt));
            } catch (RuntimeException auditException) {
                log("Payment request sent but audit logging failed", auditException);
            }
            response.getWriter().write("{\"success\":true,\"message\":\"Payment request sent to "
                    + escapeJson(debt.getCustomerEmail()) + ".\",\"debtId\":" + debtId + "}");
        } catch (RuntimeException exception) {
            log("Unable to send guest debt payment request", exception);
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "SYSTEM_UNAVAILABLE", "Unable to send this payment request.");
        }
    }

    private void appendRecord(StringBuilder json, BlacklistRecord record) {
        json.append('{').append("\"blacklistId\":").append(record.getBlacklistId()).append(',');
        appendString(json, "customerName", record.getCustomerName()).append(',');
        appendString(json, "email", record.getEmail()).append(',');
        appendString(json, "licensePlate", record.getLicensePlate()).append(',');
        appendString(json, "reason", record.getReason()).append(',');
        json.append("\"createdByStaffId\":").append(nullableNumber(record.getCreatedByStaffId())).append(',');
        appendString(json, "createdByName", record.getCreatedByName()).append(',');
        appendString(json, "createdAt", formatDate(record.getCreatedAt())).append(',');
        json.append("\"updatedByStaffId\":").append(nullableNumber(record.getUpdatedByStaffId())).append(',');
        appendString(json, "updatedByName", record.getUpdatedByName()).append(',');
        appendString(json, "updatedAt", formatDate(record.getUpdatedAt())).append(',');
        appendString(json, "entryType", record.getEntryType()).append(',');
        json.append("\"sourceDebtId\":").append(nullableNumber(record.getSourceDebtId()));
        json.append('}');
    }

    private void appendDebt(StringBuilder json, OverstayDebt debt) {
        json.append('{')
                .append("\"debtId\":").append(debt.getOverstayDebtId()).append(',')
                .append("\"bookingId\":").append(debt.getBookingId()).append(',')
                .append("\"ticketId\":").append(nullableNumber(debt.getTicketId())).append(',')
                .append("\"customerId\":").append(nullableNumber(debt.getCustomerId())).append(',');
        appendString(json, "customerName", debt.getCustomerName()).append(',');
        appendString(json, "email", debt.getCustomerEmail()).append(',');
        appendString(json, "licensePlate", debt.getLicensePlate()).append(',');
        json.append("\"amount\":").append(debt.getAmount().toPlainString()).append(',');
        appendString(json, "dueAt", formatDate(debt.getDueAt())).append(',');
        appendString(json, "status", debt.getStatus()).append(',');
        json.append("\"blacklistId\":").append(nullableNumber(debt.getBlacklistId())).append(',');
        appendString(json, "createdAt", formatDate(debt.getCreatedAt())).append(',');
        if (DebtPaymentInstructions.isEligible(debt)) {
            json.append("\"paymentRequest\":{");
            appendString(json, "bankName", DebtPaymentInstructions.BANK_NAME).append(',');
            appendString(json, "accountName", DebtPaymentInstructions.ACCOUNT_NAME).append(',');
            appendString(json, "accountNumber", DebtPaymentInstructions.ACCOUNT_NUMBER).append(',');
            appendString(json, "reference", DebtPaymentInstructions.reference(debt)).append(',');
            appendString(json, "reason", DebtPaymentInstructions.reason(debt)).append(',');
            appendString(json, "qrPayload", DebtPaymentInstructions.qrPayload(debt));
            json.append('}');
        } else {
            json.append("\"paymentRequest\":null");
        }
        json.append('}');
    }

    private void appendReport(StringBuilder json, BlacklistReportRecord report) {
        json.append('{').append("\"reportId\":").append(report.getReportId()).append(',');
        appendString(json, "customerName", report.getCustomerName()).append(',');
        appendString(json, "email", report.getEmail()).append(',');
        appendString(json, "licensePlate", report.getLicensePlate()).append(',');
        appendString(json, "reason", report.getReason()).append(',');
        appendString(json, "evidenceUrl", report.getEvidenceUrl()).append(',');
        json.append("\"bookingId\":").append(nullableNumber(report.getBookingId())).append(',');
        appendString(json, "status", report.getStatus()).append(',');
        json.append("\"reportedByStaffId\":").append(nullableNumber(report.getReportedByStaffId())).append(',');
        appendString(json, "reportedByName", report.getReportedByName()).append(',');
        appendString(json, "createdAt", formatDate(report.getCreatedAt())).append(',');
        json.append("\"reviewedByStaffId\":").append(nullableNumber(report.getReviewedByStaffId())).append(',');
        appendString(json, "reviewedByName", report.getReviewedByName()).append(',');
        appendString(json, "reviewedAt", formatDate(report.getReviewedAt())).append(',');
        appendString(json, "reviewNote", report.getReviewNote()).append(',');
        json.append("\"blacklistId\":").append(nullableNumber(report.getBlacklistId()));
        json.append('}');
    }

    private StringBuilder appendString(StringBuilder json, String key, String value) {
        json.append('"').append(key).append("\":");
        if (value == null) {
            return json.append("null");
        }
        return json.append('"').append(escapeJson(value)).append('"');
    }

    private String nullableNumber(Integer value) {
        return value == null ? "null" : String.valueOf(value);
    }

    private String formatDate(java.util.Date value) {
        return value == null ? null : new SimpleDateFormat(DATE_PATTERN, Locale.ROOT).format(value);
    }

    private void writeBlacklistError(HttpServletResponse response, BlacklistException exception)
            throws IOException {
        int status = "NOT_FOUND".equals(exception.getCode())
                || "REPORT_NOT_FOUND".equals(exception.getCode())
                || "BOOKING_NOT_FOUND".equals(exception.getCode())
                ? HttpServletResponse.SC_NOT_FOUND : HttpServletResponse.SC_CONFLICT;
        writeError(response, status, exception.getCode(), exception.getMessage());
    }

    private void prepareJson(HttpServletResponse response) {
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Access-Control-Allow-Origin", "*");
    }

    private void writeError(HttpServletResponse response, int status, String code, String message)
            throws IOException {
        response.setStatus(status);
        response.getWriter().write("{\"success\":false,\"errorCode\":\"" + escapeJson(code)
                + "\",\"message\":\"" + escapeJson(message) + "\"}");
    }

    private Integer parsePositiveId(String value) {
        try {
            int parsed = Integer.parseInt(value);
            return parsed > 0 ? Integer.valueOf(parsed) : null;
        } catch (Exception exception) {
            return null;
        }
    }

    private String trim(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    private String escapeJson(String value) {
        return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\r", "\\r").replace("\n", "\\n");
    }

    private static final class AuthContext {
        private final int staffId;
        private final String role;

        private AuthContext(int staffId, String role) {
            this.staffId = staffId;
            this.role = role;
        }

        private boolean canReview() {
            return "admin".equals(role) || "manager".equals(role);
        }
    }
}
