package controller.monthlypass;

import java.io.IOException;
import java.util.Date;
import java.util.Scanner;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dto.MonthlyPass;
import utils.JsonResponse;

/**
 * Restores a suspended monthly pass back to active.
 */
@WebServlet(name = "MonthlyPassResumeController", urlPatterns = { "/api/v1/monthly-pass/resume" })
public class MonthlyPassResumeController extends HttpServlet {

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
        if (passIdStr == null) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST, "Missing pass ID.");
            return;
        }
        MonthlyPass pass = MonthlyPassSupport.passDao().findMonthlyPass(Integer.parseInt(passIdStr));
        if (pass == null || !"SUSPENDED".equalsIgnoreCase(pass.getStatus())) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Subscription is not currently suspended.");
            return;
        }
        boolean isStaff = MonthlyPassSupport.isStaffAuthenticated(request);
        Integer custId = MonthlyPassSupport.resolveCustomerId(request);
        boolean isOwner = custId != null && pass.getCustomer() != null
                && pass.getCustomer().getCustomerId().equals(custId);
        if (!isStaff && !isOwner) {
            JsonResponse.error(response, HttpServletResponse.SC_FORBIDDEN,
                    "Access denied for modifying this pass.");
            return;
        }
        if (pass.getEndDate().before(new Date())) {
            JsonResponse.error(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Cannot resume pass because the validity duration has expired.");
            return;
        }
        try {
            pass.setStatus("ACTIVE");
            MonthlyPassSupport.passDao().edit(pass);
            JsonResponse.ok(response, "message", "Monthly pass resumed successfully.",
                    "pass", MonthlyPassSupport.passMap(pass));
        } catch (Exception e) {
            JsonResponse.error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to resume pass: " + e.getMessage());
        }
    }

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        MonthlyPassSupport.cors(response);
    }
}
