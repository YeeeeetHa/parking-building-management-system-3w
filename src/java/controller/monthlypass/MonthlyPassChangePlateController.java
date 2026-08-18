package controller.monthlypass;

import java.io.IOException;
import java.util.Scanner;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dto.MonthlyPass;

/**
 * Updates the registered license plate on an existing pass.
 */
@WebServlet(name = "MonthlyPassChangePlateController", urlPatterns = { "/api/v1/monthly-pass/change-plate" })
public class MonthlyPassChangePlateController extends HttpServlet {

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
        String newPlate = MonthlyPassSupport.extractParam(request, body, "licensePlate");
        if (passIdStr == null || newPlate == null || newPlate.trim().isEmpty()) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Pass ID and new license plate are required.");
            return;
        }
        MonthlyPass pass = MonthlyPassSupport.passDao().findMonthlyPass(Integer.parseInt(passIdStr));
        if (pass == null) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_NOT_FOUND,
                    "Subscription record not found.");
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
        String cleanPlate = newPlate.trim().toUpperCase().replaceAll("[^A-Z0-9]", "");
        MonthlyPass existing = MonthlyPassSupport.passDao().findActiveByLicensePlate(cleanPlate);
        if (existing != null && !existing.getPassId().equals(pass.getPassId())) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_CONFLICT,
                    "Vehicle plate (" + cleanPlate + ") is already registered to another active pass.");
            return;
        }
        try {
            pass.setLicensePlate(cleanPlate);
            MonthlyPassSupport.passDao().edit(pass);
            response.getWriter().write("{\"success\":true,\"message\":\"License plate updated successfully.\","
                    + "\"pass\":" + MonthlyPassSupport.passToJson(pass) + "}");
        } catch (Exception e) {
            MonthlyPassSupport.writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to update license plate: " + e.getMessage());
        }
    }

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        MonthlyPassSupport.cors(response);
    }
}
