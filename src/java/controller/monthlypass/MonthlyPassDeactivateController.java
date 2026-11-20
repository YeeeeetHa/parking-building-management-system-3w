package controller.monthlypass;

import java.io.IOException;
import java.util.Scanner;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dto.MonthlyPass;
import utils.JsonResponse;

/**
 * Deactivates an active monthly pass (owner or manager).
 */
@WebServlet(name = "MonthlyPassDeactivateController", urlPatterns = { "/api/v1/monthly-pass/deactivate" })
public class MonthlyPassDeactivateController extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        request.setCharacterEncoding("UTF-8");
        JsonResponse.prepare(response);
        String body;
        try (Scanner scanner = new Scanner(request.getInputStream(), "UTF-8")) {
            body = scanner.useDelimiter("\\A").hasNext() ? scanner.next() : "";
        }

        String passIdStr = MonthlyPassSupport.extractParam(request, body, "passId");
        String reason = MonthlyPassSupport.extractParam(request, body, "reason");
        if (passIdStr == null) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Missing pass ID to deactivate.");
            return;
        }
        Integer passId;
        try {
            passId = Integer.parseInt(passIdStr);
        } catch (NumberFormatException e) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid pass ID format.");
            return;
        }

        MonthlyPass pass = MonthlyPassSupport.passDao().findMonthlyPass(passId);
        if (pass == null) {
            JsonResponse.error(response, HttpServletResponse.SC_NOT_FOUND, "Monthly pass not found.");
            return;
        }

        boolean isManager = "manager".equals(MonthlyPassSupport.getStaffRole(request));
        Integer custId = MonthlyPassSupport.resolveCustomerId(request);
        boolean isOwner = custId != null && pass.getCustomer() != null
                && pass.getCustomer().getCustomerId().equals(custId);

        if (!isManager && !isOwner) {
            JsonResponse.error(response, HttpServletResponse.SC_FORBIDDEN,
                    "Unauthorized to deactivate this monthly pass.");
            return;
        }

        try {
            pass.setStatus("CANCELLED");
            if (reason != null && !reason.trim().isEmpty()) {
                pass.setDeactivationReason(reason.trim());
            }
            MonthlyPassSupport.passDao().edit(pass);
            JsonResponse.ok(response, "message", "Monthly pass deactivated successfully.",
                    "pass", MonthlyPassSupport.passMap(pass));
        } catch (Exception e) {
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to update pass status: " + e.getMessage());
        }
    }

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        MonthlyPassSupport.cors(response);
    }
}
