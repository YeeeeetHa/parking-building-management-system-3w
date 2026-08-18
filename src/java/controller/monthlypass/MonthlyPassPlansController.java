package controller.monthlypass;

import java.io.IOException;
import java.util.List;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dto.MonthlyPassPlan;

/**
 * Lists active monthly-pass pricing plans.
 */
@WebServlet(name = "MonthlyPassPlansController", urlPatterns = {
        "/api/v1/monthly-pass",
        "/api/v1/monthly-pass/plans" })
public class MonthlyPassPlansController extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        MonthlyPassSupport.prepareJson(response);
        MonthlyPassSupport.passDao().updateStatusForExpiredPasses();
        List<MonthlyPassPlan> plans = MonthlyPassSupport.planDao().findActivePlans();
        response.getWriter().write("{\"success\":true,\"plans\":" + MonthlyPassSupport.plansToJson(plans) + "}");
    }

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        MonthlyPassSupport.cors(response);
    }
}
