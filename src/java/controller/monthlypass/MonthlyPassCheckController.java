package controller.monthlypass;

import java.io.IOException;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dto.MonthlyPass;

/**
 * Checks whether a license plate has an active monthly pass.
 */
@WebServlet(name = "MonthlyPassCheckController", urlPatterns = { "/api/v1/monthly-pass/check" })
public class MonthlyPassCheckController extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        MonthlyPassSupport.prepareJson(response);
        MonthlyPassSupport.passDao().updateStatusForExpiredPasses();
        String plate = request.getParameter("plate");
        if (plate == null || plate.trim().isEmpty()) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Missing license plate parameter.");
            return;
        }
        MonthlyPass active = MonthlyPassSupport.passDao().findActiveByLicensePlate(plate);
        if (active != null) {
            response.getWriter().write("{\"success\":true,\"hasActivePass\":true,\"pass\":"
                    + MonthlyPassSupport.passToJson(active) + "}");
        } else {
            response.getWriter().write("{\"success\":true,\"hasActivePass\":false,"
                    + "\"message\":\"No active pass found for vehicle.\"}");
        }
    }

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        MonthlyPassSupport.cors(response);
    }
}
