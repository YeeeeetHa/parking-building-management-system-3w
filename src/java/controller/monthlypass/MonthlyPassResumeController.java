package controller.monthlypass;

import java.io.IOException;
import java.util.Date;
import java.util.Scanner;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dto.MonthlyPass;

/**
 * Restores a suspended monthly pass back to active.
 */
@WebServlet(name = "MonthlyPassResumeController", urlPatterns = { "/api/v1/monthly-pass/resume" })
public class MonthlyPassResumeController extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        request.setCharacterEncoding("UTF-8");
        MonthlyPassSupport.prepareJson(response);
        String body;
        try (Scanner scanner = new Scanner(request.getInputStream(), "UTF-8")) {
            body = scanner.useDelimiter("\\A").hasNext() ? scanner.next() : "";
        }

        String passIdStr = MonthlyPassSupport.extractParam(request, body, "passId");
        if (passIdStr == null) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Missing pass ID.");
            return;
        }
        MonthlyPass pass = MonthlyPassSupport.passDao().findMonthlyPass(Integer.parseInt(passIdStr));
        if (pass == null || !"SUSPENDED".equalsIgnoreCase(pass.getStatus())) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Subscription is not currently suspended.");
            return;
        }
        boolean isStaff = MonthlyPassSupport.isStaffAuthenticated(request);
        Integer custId = MonthlyPassSupport.resolveCustomerId(request);
        boolean isOwner = custId != null && pass.getCustomer() != null
                && pass.getCustomer().getCustomerId().equals(custId);
        if (!isStaff && !isOwner) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_FORBIDDEN,
                    "Access denied for modifying this pass.");
            return;
        }
        if (pass.getEndDate().before(new Date())) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Cannot resume pass because the validity duration has expired.");
            return;
        }
        try {
            pass.setStatus("ACTIVE");
            MonthlyPassSupport.passDao().edit(pass);
            response.getWriter().write("{\"success\":true,\"message\":\"Monthly pass resumed successfully.\","
                    + "\"pass\":" + MonthlyPassSupport.passToJson(pass) + "}");
        } catch (Exception e) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to resume pass: " + e.getMessage());
        }
    }

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        MonthlyPassSupport.cors(response);
    }
}
