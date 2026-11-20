package controller.monthlypass;

import java.io.IOException;
import java.util.List;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dto.MonthlyPass;
import utils.JsonResponse;

/**
 * Lists the authenticated customer's monthly passes.
 */
@WebServlet(name = "MonthlyPassMyPassesController", urlPatterns = { "/api/v1/monthly-pass/my-passes" })
public class MonthlyPassMyPassesController extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        JsonResponse.prepare(response);
        MonthlyPassSupport.passDao().updateStatusForExpiredPasses();
        Integer customerId = MonthlyPassSupport.resolveCustomerId(request);
        if (customerId == null) {
            JsonResponse.error(response, HttpServletResponse.SC_UNAUTHORIZED,
                    "Please log in to view your monthly passes.");
            return;
        }
        List<MonthlyPass> list = MonthlyPassSupport.passDao().findByCustomerId(customerId);
        JsonResponse.ok(response, "passes", MonthlyPassSupport.passesList(list));
    }

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        MonthlyPassSupport.cors(response);
    }
}
