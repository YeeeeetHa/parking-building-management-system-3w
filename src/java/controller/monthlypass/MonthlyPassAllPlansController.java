package controller.monthlypass;

import java.io.IOException;
import java.util.List;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dto.MonthlyPassPlan;

/**
 * Lists all monthly-pass plans including inactive tiers for parking managers.
 */
@WebServlet(name = "MonthlyPassAllPlansController", urlPatterns = { "/api/v1/monthly-pass/all-plans" })
public class MonthlyPassAllPlansController extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        MonthlyPassSupport.prepareJson(response);
        MonthlyPassSupport.passDao().updateStatusForExpiredPasses();
        if (!"manager".equals(MonthlyPassSupport.getStaffRole(request))) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_FORBIDDEN,
                    "Manager access required.");
            return;
        }
        List<MonthlyPassPlan> allPlans = MonthlyPassSupport.planDao().findMonthlyPassPlanEntities();
        response.getWriter().write("{\"success\":true,\"plans\":" + MonthlyPassSupport.plansToJson(allPlans) + "}");
    }

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        MonthlyPassSupport.cors(response);
    }
}
