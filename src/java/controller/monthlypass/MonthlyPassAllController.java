package controller.monthlypass;

import java.io.IOException;
import java.util.List;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dto.MonthlyPass;

/**
 * Lists all monthly passes (staff/admin monitoring).
 */
@WebServlet(name = "MonthlyPassAllController", urlPatterns = { "/api/v1/monthly-pass/all" })
public class MonthlyPassAllController extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        MonthlyPassSupport.prepareJson(response);
        MonthlyPassSupport.passDao().updateStatusForExpiredPasses();
        if (!MonthlyPassSupport.isStaffAuthenticated(request)) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_UNAUTHORIZED,
                    "Staff authentication required.");
            return;
        }
        List<MonthlyPass> list = MonthlyPassSupport.passDao().findMonthlyPassEntities();
        response.getWriter().write("{\"success\":true,\"passes\":" + MonthlyPassSupport.passesToJson(list) + "}");
    }

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        MonthlyPassSupport.cors(response);
    }
}
