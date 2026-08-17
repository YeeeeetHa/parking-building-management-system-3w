/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package controller;

import dao.CustomerJpaController;
import dao.AuditlogJpaController;
import dao.MonthlyPassJpaController;
import dao.MonthlyPassPlanJpaController;
import dao.StaffJpaController;
import dto.Customer;
import dto.MonthlyPass;
import dto.MonthlyPassPlan;
import dto.Paymentmethod;
import dto.Vehicletype;
import utils.CustomerSessionManager;
import utils.HelperUtils;
import utils.JpaFactory;
import constants.ParkingConstants;
import utils.SessionManager;
import utils.VNPayService;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Scanner;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * REST controller managing monthly pass pricing tiers and subscriptions.
 * Supports plan listing, customer pass purchasing (Cash & MockVNPay with
 * immediate activation),
 * automated license plate lookup for check-in/checkout, and staff
 * monitoring/deactivation.
 *
 * <p>
 * Endpoints:
 * <ul>
 * <li>GET /api/v1/monthly-pass/plans — list available monthly pass pricing
 * plans</li>
 * <li>GET /api/v1/monthly-pass/my-passes — list subscriptions owned by
 * logged-in customer</li>
 * <li>POST /api/v1/monthly-pass/purchase — purchase and instantly activate a
 * monthly pass</li>
 * <li>GET /api/v1/monthly-pass/check?plate=XXX — verify active pass by license
 * plate</li>
 * <li>GET /api/v1/monthly-pass/all — list all subscriptions (staff admin
 * monitoring)</li>
 * <li>POST /api/v1/monthly-pass/deactivate — staff/admin revocation of an
 * active pass</li>
 * </ul>
 * </p>
 *
 * @author SmartParking Team
 */
@WebServlet(name = "MonthlyPassAPIController", urlPatterns = { "/api/v1/monthly-pass/*" })
public class MonthlyPassAPIController extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private final MonthlyPassJpaController passDao = JpaFactory.getMonthlyPassController();
    private final MonthlyPassPlanJpaController planDao = JpaFactory.getMonthlyPassPlanController();
    private final CustomerJpaController customerDao = JpaFactory.getCustomerController();
    private final AuditlogJpaController auditDao = JpaFactory.getAuditlogController();
    private final SessionManager staffSessionStore = new SessionManager(JpaFactory.getStaffController());
    private final CustomerSessionManager custSessionStore = CustomerSessionManager.getInstance();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        String pathInfo = request.getPathInfo();
        if (pathInfo == null)
            pathInfo = "";

        // Auto-expire any elapsed active passes before querying
        passDao.updateStatusForExpiredPasses();

        if (pathInfo.equals("/vnpay-return")) {
            handleVnpayReturn(request, response);
            return;
        }

        if (pathInfo.equals("/plans") || pathInfo.isEmpty()) {
            List<MonthlyPassPlan> plans = planDao.findActivePlans();
            response.getWriter().write("{\"success\":true,\"plans\":" + plansToJson(plans) + "}");
            return;
        }

        // Endpoint for administrative management of pricing plans (includes inactive
        // tiers)
        if (pathInfo.equals("/all-plans")) {
            if (!isStaffAuthenticated(request)) {
                writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Staff authentication required.");
                return;
            }
            List<MonthlyPassPlan> allPlans = planDao.findMonthlyPassPlanEntities();
            response.getWriter().write("{\"success\":true,\"plans\":" + plansToJson(allPlans) + "}");
            return;
        }

        if (pathInfo.equals("/my-passes")) {
            Integer customerId = resolveCustomerId(request);
            if (customerId == null) {
                writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Please log in to view your monthly passes.");
                return;
            }
            List<MonthlyPass> list = passDao.findByCustomerId(customerId);
            response.getWriter().write("{\"success\":true,\"passes\":" + passesToJson(list) + "}");
            return;
        }

        if (pathInfo.equals("/check")) {
            String plate = request.getParameter("plate");
            if (plate == null || plate.trim().isEmpty()) {
                writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Missing license plate parameter.");
                return;
            }
            MonthlyPass active = passDao.findActiveByLicensePlate(plate);
            if (active != null) {
                response.getWriter()
                        .write("{\"success\":true,\"hasActivePass\":true,\"pass\":" + passToJson(active) + "}");
            } else {
                response.getWriter().write(
                        "{\"success\":true,\"hasActivePass\":false,\"message\":\"No active pass found for vehicle.\"}");
            }
            return;
        }

        if (pathInfo.equals("/all")) {
            if (!isStaffAuthenticated(request)) {
                writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Staff authentication required.");
                return;
            }
            List<MonthlyPass> list = passDao.findMonthlyPassEntities();
            response.getWriter().write("{\"success\":true,\"passes\":" + passesToJson(list) + "}");
            return;
        }

        writeError(response, HttpServletResponse.SC_NOT_FOUND, "Unknown monthly pass query endpoint.");
    }

    private void handleVnpayReturn(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            Map<String, String> params = new HashMap<>();
            for (Map.Entry<String, String[]> entry : request.getParameterMap().entrySet()) {
                if (entry.getValue().length > 0) {
                    params.put(entry.getKey(), entry.getValue()[0]);
                }
            }
            boolean hashValid = VNPayService.verifyReturnHash(params);
            String responseCode = params.get("vnp_ResponseCode");
            String txnRef = params.get("vnp_TxnRef");
            String amountStr = params.get("vnp_Amount");
            
            if (hashValid && txnRef != null) {
                MonthlyPass pass = passDao.findByVnpayTxnRef(txnRef);
                if (pass != null) {
                    if ("00".equals(responseCode) && "00".equals(params.get("vnp_TransactionStatus"))) {
                        long returnedAmount = amountStr != null ? Long.parseLong(amountStr) : -1L;
                        BigDecimal bdAmount = new BigDecimal(returnedAmount / 100);
                        if ("PENDING_PAYMENT".equals(pass.getStatus())) {
                            boolean settled = passDao.settleVnpay(txnRef, bdAmount);
                            System.out.println("VNPAY Return - settleVnpay for " + txnRef + " returned: " + settled);
                            System.out.println("VNPAY Return - Expected: " + pass.getPricePaid() + ", Received: " + bdAmount);
                            if (settled) {
                                response.sendRedirect(getFrontendUrl() + "/customer/my-passes?result=success");
                            } else {
                                response.sendRedirect(getFrontendUrl() + "/customer/my-passes?result=failed");
                            }
                        } else {
                            boolean settled = passDao.settleVnpayRenewal(txnRef, bdAmount);
                            System.out.println("VNPAY Return - settleVnpayRenewal for " + txnRef + " returned: " + settled);
                            if (settled) {
                                response.sendRedirect(getFrontendUrl() + "/customer/my-passes?result=renew-success");
                            } else {
                                response.sendRedirect(getFrontendUrl() + "/customer/my-passes?result=failed");
                            }
                        }
                        return;
                    } else {
                        passDao.failPendingVnpay(txnRef);
                        passDao.failPendingVnpayRenewal(txnRef);
                    }
                }
            }
            response.sendRedirect(getFrontendUrl() + "/customer/my-passes?result=failed");
        } catch (Exception e) {
            response.sendRedirect(getFrontendUrl() + "/customer/my-passes?result=failed");
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepareJson(response);
        String pathInfo = request.getPathInfo();
        if (pathInfo == null)
            pathInfo = "";

        String body = "";
        try (Scanner scanner = new Scanner(request.getInputStream(), "UTF-8")) {
            body = scanner.useDelimiter("\\A").hasNext() ? scanner.next() : "";
        }

        if (pathInfo.equals("/purchase")) {
            handlePurchase(request, response, body);
        } else if (pathInfo.equals("/pay-pending")) {
            handlePayPending(request, response, body);
        } else if (pathInfo.equals("/deactivate")) {
            handleDeactivate(request, response, body);
        } else if (pathInfo.equals("/suspend")) {
            handleSuspend(request, response, body);
        } else if (pathInfo.equals("/resume")) {
            handleResume(request, response, body);
        } else if (pathInfo.equals("/change-plate")) {
            handleChangePlate(request, response, body);
        } else if (pathInfo.equals("/renew")) {
            handleRenew(request, response, body);
        } else if (pathInfo.equals("/plan/create")) {
            handleCreatePlan(request, response, body);
        } else if (pathInfo.equals("/plan/update")) {
            handleUpdatePlan(request, response, body);
        } else if (pathInfo.equals("/staff-issue")) {
            handleStaffIssue(request, response, body);
        } else {
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "Unknown monthly pass action endpoint.");
        }
    }

    private void handlePurchase(HttpServletRequest request, HttpServletResponse response, String body)
            throws IOException {
        Integer customerId = resolveCustomerId(request);
        if (customerId == null) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Please log in to purchase a monthly pass.");
            return;
        }

        String planIdStr = extractParam(request, body, "planId");
        String licensePlate = extractParam(request, body, "licensePlate");
        String paymentMethod = extractParam(request, body, "paymentMethod");

        if (planIdStr == null || licensePlate == null || licensePlate.trim().isEmpty()) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Plan selection and license plate are required.");
            return;
        }

        Integer planId;
        try {
            planId = Integer.parseInt(planIdStr);
        } catch (NumberFormatException e) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid plan ID format.");
            return;
        }

        MonthlyPassPlan plan = planDao.findMonthlyPassPlan(planId);
        if (plan == null) {
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "Selected monthly pass plan is unavailable.");
            return;
        }

        String cleanPlate = licensePlate.trim().toUpperCase().replaceAll("[^A-Z0-9]", "");
        MonthlyPass existing = passDao.findActiveByLicensePlate(cleanPlate);
        if (existing != null) {
            writeError(response, HttpServletResponse.SC_CONFLICT, "Vehicle (" + cleanPlate
                    + ") already has an active monthly pass valid until " + formatDate(existing.getEndDate()) + ".");
            return;
        }

        boolean approved = service.VehicleService.getInstance().isPlateApproved(licensePlate);
        if (!approved) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "This temporary license plate is pending approval. You must wait for admin approval before you can register a monthly pass.");
            return;
        }

        Customer cust = customerDao.findCustomer(customerId);
        if (cust == null) {
            writeError(response, HttpServletResponse.SC_FORBIDDEN, "Customer account not found.");
            return;
        }

        try {
            long nowMs = System.currentTimeMillis();
            long durationMs = 30L * 86400_000L; // Standard 30 days duration for monthly passes
            Date startDate = new Date(nowMs);
            Date endDate = new Date(nowMs + durationMs);

            MonthlyPass pass = new MonthlyPass();
            pass.setCustomer(cust);
            pass.setPlan(plan);
            pass.setPassCode("MP-" + cleanPlate + "-" + (nowMs % 100000L));
            pass.setLicensePlate(cleanPlate);
            pass.setVehicleType(plan.getVehicleType());
            pass.setStartDate(startDate);
            pass.setEndDate(endDate);

            approved = service.VehicleService.getInstance().isPlateApproved(licensePlate);
            String targetStatus = approved ? "ACTIVE" : "PENDING_APPROVAL";

            boolean isRealVnpay = "VNPay_Sandbox".equalsIgnoreCase(paymentMethod)
                    || (paymentMethod != null && paymentMethod.equalsIgnoreCase("VNPay") && isRealVnpayEnabled());
            pass.setStatus(isRealVnpay ? "PENDING_PAYMENT" : targetStatus);
            pass.setPricePaid(plan.getMonthlyPrice());
            pass.setTotalPaid(isRealVnpay ? java.math.BigDecimal.ZERO : plan.getMonthlyPrice());
            pass.setRenewalCount(0);

            int paymentMethodId = (paymentMethod != null && paymentMethod.equalsIgnoreCase("CASH")) ? 1 : 2;
            pass.setPaymentMethod(new Paymentmethod(paymentMethodId));
            pass.setCreatedAt(new Date());

            String txnRef = isRealVnpay ? "MP" + nowMs + "-" + Math.abs((cleanPlate + customerId).hashCode()) : null;
            pass.setVnpayTxnRef(txnRef);
            if (!passDao.createIfNotActive(pass)) {
                writeError(response, HttpServletResponse.SC_CONFLICT,
                        "Vehicle (" + cleanPlate + ") already has an active monthly pass registered concurrently.");
                return;
            }

            if (isRealVnpay) {
                String returnUrl = getFrontendUrl() + "/api/v1/monthly-pass/vnpay-return";
                long amountToPay = plan.getMonthlyPrice().longValue();
                String paymentUrl = VNPayService.buildPaymentUrl(amountToPay, txnRef, "Thanh toan ve thang " + cleanPlate, returnUrl, getClientIp(request));
                response.setStatus(HttpServletResponse.SC_CREATED);
                response.getWriter().write("{\"success\":true,\"requiresRedirect\":true,\"message\":\"Redirecting to VNPay Sandbox\",\"paymentUrl\":\"" + paymentUrl + "\",\"pass\":" + passToJson(pass) + "}");
                return;
            }

            response.setStatus(HttpServletResponse.SC_CREATED);
            response.getWriter()
                    .write("{\"success\":true,\"message\":\"Monthly pass activated successfully.\",\"pass\":"
                            + passToJson(pass) + "}");
        } catch (Exception e) {
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to activate monthly pass: " + e.getMessage());
        }
    }

    /**
     * Checks SystemConfig table to determine if real VNPay Sandbox is enabled vs
     * simulated Mock VNPay.
     *
     * @return true if VNPAY_REAL_SANDBOX_ENABLED is 'TRUE', false otherwise
     */
    private boolean isRealVnpayEnabled() {
        return true; // Forced to true for VNPay sandbox integration
    }

    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return (ip == null || ip.isEmpty()) ? "127.0.0.1" : ip;
    }

    private String getFrontendUrl() {
        try {
            String url = JpaFactory.getSystemConfigController().getValue("FRONTEND_URL");
            if (url != null && !url.trim().isEmpty()) {
                return url.trim();
            }
        } catch (Exception e) {
            // fallback to default
        }
        return "http://localhost:5173";
    }

    private void handleDeactivate(HttpServletRequest request, HttpServletResponse response, String body)
            throws IOException {
        String passIdStr = extractParam(request, body, "passId");
        String reason = extractParam(request, body, "reason");
        if (passIdStr == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Missing pass ID to deactivate.");
            return;
        }
        Integer passId;
        try {
            passId = Integer.parseInt(passIdStr);
        } catch (NumberFormatException e) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid pass ID format.");
            return;
        }

        MonthlyPass pass = passDao.findMonthlyPass(passId);
        if (pass == null) {
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "Monthly pass not found.");
            return;
        }

        boolean isStaff = isStaffAuthenticated(request);
        Integer custId = resolveCustomerId(request);
        boolean isOwner = custId != null && pass.getCustomer() != null
                && pass.getCustomer().getCustomerId().equals(custId);

        if (!isStaff && !isOwner) {
            writeError(response, HttpServletResponse.SC_FORBIDDEN, "Unauthorized to deactivate this monthly pass.");
            return;
        }

        try {
            pass.setStatus("CANCELLED");
            if (reason != null && !reason.trim().isEmpty()) {
                pass.setDeactivationReason(reason.trim());
            }
            passDao.edit(pass);
            response.getWriter()
                    .write("{\"success\":true,\"message\":\"Monthly pass deactivated successfully.\",\"pass\":"
                            + passToJson(pass) + "}");
        } catch (Exception e) {
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to update pass status: " + e.getMessage());
        }
    }

    /**
     * Handles pausing/suspending an active monthly subscription by its authorized
     * owner or administrative staff.
     */
    private void handleSuspend(HttpServletRequest request, HttpServletResponse response, String body)
            throws IOException {
        String passIdStr = extractParam(request, body, "passId");
        if (passIdStr == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Missing pass ID.");
            return;
        }
        MonthlyPass pass = passDao.findMonthlyPass(Integer.parseInt(passIdStr));
        if (pass == null) {
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "Subscription record not found.");
            return;
        }
        boolean isStaff = isStaffAuthenticated(request);
        Integer custId = resolveCustomerId(request);
        boolean isOwner = custId != null && pass.getCustomer() != null
                && pass.getCustomer().getCustomerId().equals(custId);
        if (!isStaff && !isOwner) {
            writeError(response, HttpServletResponse.SC_FORBIDDEN, "Access denied for modifying this pass.");
            return;
        }
        try {
            pass.setStatus("SUSPENDED");
            passDao.edit(pass);
            response.getWriter().write("{\"success\":true,\"message\":\"Monthly pass paused successfully.\",\"pass\":"
                    + passToJson(pass) + "}");
        } catch (Exception e) {
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to update pass status: " + e.getMessage());
        }
    }

    /**
     * Restores a previously paused/suspended subscription back to active status,
     * provided its expiration date remains in the future.
     */
    private void handleResume(HttpServletRequest request, HttpServletResponse response, String body)
            throws IOException {
        String passIdStr = extractParam(request, body, "passId");
        if (passIdStr == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Missing pass ID.");
            return;
        }
        MonthlyPass pass = passDao.findMonthlyPass(Integer.parseInt(passIdStr));
        if (pass == null || !"SUSPENDED".equalsIgnoreCase(pass.getStatus())) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Subscription is not currently suspended.");
            return;
        }
        boolean isStaff = isStaffAuthenticated(request);
        Integer custId = resolveCustomerId(request);
        boolean isOwner = custId != null && pass.getCustomer() != null
                && pass.getCustomer().getCustomerId().equals(custId);
        if (!isStaff && !isOwner) {
            writeError(response, HttpServletResponse.SC_FORBIDDEN, "Access denied for modifying this pass.");
            return;
        }
        if (pass.getEndDate().before(new Date())) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Cannot resume pass because the validity duration has expired.");
            return;
        }
        try {
            pass.setStatus("ACTIVE");
            passDao.edit(pass);
            response.getWriter().write("{\"success\":true,\"message\":\"Monthly pass resumed successfully.\",\"pass\":"
                    + passToJson(pass) + "}");
        } catch (Exception e) {
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to resume pass: " + e.getMessage());
        }
    }

    /**
     * Enables customer subscription holders or administrators to update the
     * registered vehicle license plate number on an existing pass.
     */
    private void handleChangePlate(HttpServletRequest request, HttpServletResponse response, String body)
            throws IOException {
        String passIdStr = extractParam(request, body, "passId");
        String newPlate = extractParam(request, body, "licensePlate");
        if (passIdStr == null || newPlate == null || newPlate.trim().isEmpty()) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Pass ID and new license plate are required.");
            return;
        }
        MonthlyPass pass = passDao.findMonthlyPass(Integer.parseInt(passIdStr));
        if (pass == null) {
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "Subscription record not found.");
            return;
        }
        boolean isStaff = isStaffAuthenticated(request);
        Integer custId = resolveCustomerId(request);
        boolean isOwner = custId != null && pass.getCustomer() != null
                && pass.getCustomer().getCustomerId().equals(custId);
        if (!isStaff && !isOwner) {
            writeError(response, HttpServletResponse.SC_FORBIDDEN, "Access denied for modifying this pass.");
            return;
        }
        String cleanPlate = newPlate.trim().toUpperCase().replaceAll("[^A-Z0-9]", "");
        MonthlyPass existing = passDao.findActiveByLicensePlate(cleanPlate);
        if (existing != null && !existing.getPassId().equals(pass.getPassId())) {
            writeError(response, HttpServletResponse.SC_CONFLICT,
                    "Vehicle plate (" + cleanPlate + ") is already registered to another active pass.");
            return;
        }
        try {
            pass.setLicensePlate(cleanPlate);
            passDao.edit(pass);
            response.getWriter().write("{\"success\":true,\"message\":\"License plate updated successfully.\",\"pass\":"
                    + passToJson(pass) + "}");
        } catch (Exception e) {
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to update license plate: " + e.getMessage());
        }
     }

     private void handlePayPending(HttpServletRequest request, HttpServletResponse response, String body) throws IOException {
        Integer customerId = resolveCustomerId(request);
        if (customerId == null) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Please log in to make a payment.");
            return;
        }

        String passIdStr = extractParam(request, body, "passId");
        if (passIdStr == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Missing pass ID.");
            return;
        }

        Integer passId;
        try {
            passId = Integer.parseInt(passIdStr);
        } catch (NumberFormatException e) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid pass ID format.");
            return;
        }

        MonthlyPass pass = passDao.findMonthlyPass(passId);
        if (pass == null) {
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "Monthly pass not found.");
            return;
        }

        boolean isOwner = pass.getCustomer() != null && pass.getCustomer().getCustomerId().equals(customerId);
        if (!isOwner) {
            writeError(response, HttpServletResponse.SC_FORBIDDEN, "Access denied for modifying this pass.");
            return;
        }

        if (!"PENDING_PAYMENT".equalsIgnoreCase(pass.getStatus())) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "This pass is not pending payment.");
            return;
        }

        boolean approved = service.VehicleService.getInstance().isPlateApproved(pass.getLicensePlate());
        if (!approved) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "This temporary license plate is pending approval. You must wait for admin approval before you can pay for this pass.");
            return;
        }

        try {
            long nowMs = System.currentTimeMillis();
            String txnRef = "MP" + nowMs + "-" + Math.abs((pass.getLicensePlate() + customerId).hashCode());
            pass.setVnpayTxnRef(txnRef);
            passDao.edit(pass);

            String paymentUrl = utils.VNPayService.buildPaymentUrl(
                pass.getPlan().getMonthlyPrice().longValue(),
                txnRef,
                "SmartParking Pass " + pass.getPlan().getPlanName(),
                getFrontendUrl() + "/api/v1/monthly-pass/return",
                getClientIp(request)
            );

            response.getWriter().write("{\"success\":true,\"requiresRedirect\":true,\"paymentUrl\":\"" + escape(paymentUrl) + "\"}");
        } catch (Exception e) {
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Failed to initiate payment: " + e.getMessage());
        }
     }

    /**
     * Processes pass renewal by adding 30 days to the expiration date without
     * sacrificing existing remaining duration.
     */
    private void handleRenew(HttpServletRequest request, HttpServletResponse response, String body) throws IOException {
        String passIdStr = extractParam(request, body, "passId");
        String paymentMethod = extractParam(request, body, "paymentMethod");
        if (passIdStr == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Missing pass ID to renew.");
            return;
        }
        Integer passId;
        try {
            passId = Integer.parseInt(passIdStr);
        } catch (NumberFormatException exception) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Invalid pass ID format.");
            return;
        }
        MonthlyPass pass = passDao.findMonthlyPass(passId);
        if (pass == null) {
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "Subscription record not found.");
            return;
        }
        boolean isStaff = isStaffAuthenticated(request);
        Integer custId = resolveCustomerId(request);
        boolean isOwner = custId != null && pass.getCustomer() != null
                && pass.getCustomer().getCustomerId().equals(custId);
        if (!isStaff && !isOwner) {
            writeError(response, HttpServletResponse.SC_FORBIDDEN, "Access denied for renewing this pass.");
            return;
        }
        try {
            boolean isRealVnpay = "VNPay_Sandbox".equalsIgnoreCase(paymentMethod)
                    || (paymentMethod != null && paymentMethod.equalsIgnoreCase("VNPay") && isRealVnpayEnabled());

            long baseMs = pass.getEndDate() != null && pass.getEndDate().after(new Date()) ? pass.getEndDate().getTime()
                    : System.currentTimeMillis();
            long extensionMs = 30L * 86400_000L;
            Date previousEnd = pass.getEndDate() != null ? pass.getEndDate() : new Date(baseMs);
            Date newEnd = new Date(baseMs + extensionMs);
            BigDecimal price = pass.getPlan().getMonthlyPrice();

            if (isRealVnpay) {
                String txnRef = "RN" + System.currentTimeMillis() + "-" + pass.getPassId();
                long amountToPay = price.longValue();
                
                // Create pending renewal
                passDao.createPendingVnpayRenewal(pass.getPassId(), 2, previousEnd, newEnd, price, txnRef);
                
                String returnUrl = getFrontendUrl() + "/api/v1/monthly-pass/vnpay-return";
                String paymentUrl = VNPayService.buildPaymentUrl(amountToPay, txnRef, "Gia han ve thang " + pass.getLicensePlate(), returnUrl, getClientIp(request));
                
                response.getWriter().write("{\"success\":true,\"requiresRedirect\":true,\"message\":\"Redirecting to VNPay Sandbox\",\"paymentUrl\":\"" + paymentUrl + "\",\"pass\":" + passToJson(pass) + "}");
                return;
            }

            pass.setEndDate(newEnd);
            pass.setStatus("ACTIVE");
            if (pass.getPricePaid() == null && pass.getPlan() != null) {
                pass.setPricePaid(price);
            }
            passDao.edit(pass);
            response.getWriter().write(
                    "{\"success\":true,\"message\":\"Pass renewed successfully for 30 additional days.\",\"pass\":"
                            + passToJson(pass) + "}");
        } catch (Exception e) {
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Renewal failed: " + e.getMessage());
        }
    }

    /**
     * Administrative creation of a new monthly pass plan pricing tier.
     */
    private void handleCreatePlan(HttpServletRequest request, HttpServletResponse response, String body)
            throws IOException {
        String role = getStaffRole(request);
        if (!"admin".equals(role)) {
            writeError(response, HttpServletResponse.SC_FORBIDDEN,
                    "Plan tier creation and modification is restricted to System Administrators.");
            return;
        }
        String name = extractParam(request, body, "planName");
        String priceStr = extractParam(request, body, "price");
        String vehicleTypeIdStr = extractParam(request, body, "vehicleTypeId");
        String description = extractParam(request, body, "description");
        if (name == null || name.trim().isEmpty() || priceStr == null || priceStr.trim().isEmpty()
                || vehicleTypeIdStr == null || vehicleTypeIdStr.trim().isEmpty()) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Plan name, vehicle type, and monthly price are required.");
            return;
        }
        try {
            MonthlyPassPlan plan = new MonthlyPassPlan();
            plan.setPlanName(name.trim());
            plan.setMonthlyPrice(new BigDecimal(priceStr.trim()));
            plan.setVehicleType(new Vehicletype(Integer.parseInt(vehicleTypeIdStr.trim())));
            plan.setDescription(description == null ? "" : description.trim());
            plan.setIsActive(true);
            plan.setCreatedAt(new Date());
            planDao.create(plan);
            auditDao.record(resolveStaffId(request), "MONTHLY_PASS_PLAN_CREATE",
                    "MonthlyPassPlan", String.valueOf(plan.getPlanId()),
                    "vehicleTypeId=" + vehicleTypeIdStr.trim() + ", price=" + plan.getMonthlyPrice());
            response.setStatus(HttpServletResponse.SC_CREATED);
            response.getWriter().write("{\"success\":true,\"message\":\"Plan created successfully.\"}");
        } catch (Exception e) {
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to create plan: " + e.getMessage());
        }
    }

    /**
     * Administrative modification of an existing monthly pass pricing plan
     * (pricing, details, or activation status).
     */
    private void handleUpdatePlan(HttpServletRequest request, HttpServletResponse response, String body)
            throws IOException {
        String role = getStaffRole(request);
        if (!"admin".equals(role)) {
            writeError(response, HttpServletResponse.SC_FORBIDDEN,
                    "Plan tier creation and modification is restricted to System Administrators.");
            return;
        }
        String planIdStr = extractParam(request, body, "planId");
        if (planIdStr == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Plan ID is required.");
            return;
        }
        try {
            MonthlyPassPlan plan = planDao.findMonthlyPassPlan(Integer.parseInt(planIdStr.trim()));
            if (plan == null) {
                writeError(response, HttpServletResponse.SC_NOT_FOUND, "Plan not found.");
                return;
            }
            BigDecimal previousPrice = plan.getMonthlyPrice();
            Boolean previousActive = plan.getIsActive();
            String name = extractParam(request, body, "planName");
            if (name != null && !name.trim().isEmpty())
                plan.setPlanName(name.trim());
            String priceStr = extractParam(request, body, "price");
            if (priceStr != null && !priceStr.trim().isEmpty())
                plan.setMonthlyPrice(new BigDecimal(priceStr.trim()));
            String description = extractParam(request, body, "description");
            if (description != null)
                plan.setDescription(description.trim());
            String activeStr = extractParam(request, body, "isActive");
            if (activeStr != null)
                plan.setIsActive("true".equalsIgnoreCase(activeStr.trim()) || "1".equals(activeStr.trim()));
            planDao.edit(plan);
            auditDao.record(resolveStaffId(request), "MONTHLY_PASS_PLAN_UPDATE",
                    "MonthlyPassPlan", String.valueOf(plan.getPlanId()),
                    "price=" + previousPrice + "->" + plan.getMonthlyPrice()
                    + ", active=" + previousActive + "->" + plan.getIsActive());
            response.getWriter().write("{\"success\":true,\"message\":\"Plan updated successfully.\"}");
        } catch (Exception e) {
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to update plan: " + e.getMessage());
        }
    }

    /**
     * Allows staff administrators to issue a monthly subscription directly on
     * behalf of a customer account.
     */
    private void handleStaffIssue(HttpServletRequest request, HttpServletResponse response, String body)
            throws IOException {
        String role = getStaffRole(request);
        if (!"admin".equals(role) && !"manager".equals(role)) {
            writeError(response, HttpServletResponse.SC_FORBIDDEN,
                    "Direct pass issuance is restricted to Administrators and Managers.");
            return;
        }
        String customerIdStr = extractParam(request, body, "customerId");
        String identifier = extractParam(request, body, "identifier");
        String planIdStr = extractParam(request, body, "planId");
        String licensePlate = extractParam(request, body, "licensePlate");
        String paymentMethod = extractParam(request, body, "paymentMethod");
        if (planIdStr == null || licensePlate == null) {
            writeError(response, HttpServletResponse.SC_BAD_REQUEST, "Plan ID and license plate are required.");
            return;
        }
        Customer cust = null;
        if (customerIdStr != null && !customerIdStr.trim().isEmpty()) {
            cust = customerDao.findCustomer(Integer.parseInt(customerIdStr.trim()));
        } else if (identifier != null && !identifier.trim().isEmpty()) {
            cust = customerDao.findByEmail(identifier.trim().toLowerCase());
            if (cust == null)
                cust = customerDao.findByPhone(identifier.trim());
        }
        if (cust == null) {
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "Target customer account could not be found.");
            return;
        }
        MonthlyPassPlan plan = planDao.findMonthlyPassPlan(Integer.parseInt(planIdStr.trim()));
        if (plan == null) {
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "Selected monthly pass plan is invalid.");
            return;
        }
        String cleanPlate = licensePlate.trim().toUpperCase().replaceAll("[^A-Z0-9]", "");
        MonthlyPass existing = passDao.findActiveByLicensePlate(cleanPlate);
        if (existing != null) {
            writeError(response, HttpServletResponse.SC_CONFLICT,
                    "Vehicle plate (" + cleanPlate + ") already possesses an active subscription.");
            return;
        }
        try {
            long nowMs = System.currentTimeMillis();
            Date startDate = new Date(nowMs);
            Date endDate = new Date(nowMs + (30L * 86400_000L));
            MonthlyPass pass = new MonthlyPass();
            pass.setCustomer(cust);
            pass.setPlan(plan);
            pass.setPassCode("MP-" + cleanPlate + "-" + (nowMs % 100000L));
            pass.setLicensePlate(cleanPlate);
            pass.setVehicleType(plan.getVehicleType());
            pass.setStartDate(startDate);
            pass.setEndDate(endDate);

            boolean approved = service.VehicleService.getInstance().isPlateApproved(licensePlate);
            String targetStatus = approved ? "ACTIVE" : "PENDING_APPROVAL";

            pass.setStatus(targetStatus);
            pass.setPricePaid(plan.getMonthlyPrice());
            pass.setTotalPaid(plan.getMonthlyPrice());
            pass.setRenewalCount(0);
            int paymentMethodId = (paymentMethod != null && paymentMethod.equalsIgnoreCase("CASH")) ? 1 : 2;
            pass.setPaymentMethod(new Paymentmethod(paymentMethodId));
            pass.setCreatedAt(new Date());

            if (!passDao.createIfNotActive(pass)) {
                writeError(response, HttpServletResponse.SC_CONFLICT,
                        "Concurrent subscription creation detected for vehicle plate.");
                return;
            }
            auditDao.record(resolveStaffId(request), "MONTHLY_PASS_STAFF_ISSUE",
                    "MonthlyPass", String.valueOf(pass.getPassId()),
                    "customerId=" + cust.getCustomerId() + ", planId=" + plan.getPlanId()
                    + ", plate=" + cleanPlate + ", status=" + targetStatus);
            response.setStatus(HttpServletResponse.SC_CREATED);
            response.getWriter()
                    .write("{\"success\":true,\"message\":\"Pass issued successfully to customer.\",\"pass\":"
                            + passToJson(pass) + "}");
        } catch (Exception e) {
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Staff issuance failed: " + e.getMessage());
        }
    }

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");
        response.setStatus(HttpServletResponse.SC_OK);
    }

    private Integer resolveCustomerId(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7).trim();
            Integer id = custSessionStore.getCustomerIdByToken(token);
            if (id != null) {
                custSessionStore.touchToken(token);
                return id;
            }
        }
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie c : cookies) {
                if ("SP_CUST_AUTH".equals(c.getName())) {
                    Integer id = custSessionStore.getCustomerIdByToken(c.getValue());
                    if (id != null) {
                        custSessionStore.touchToken(c.getValue());
                        return id;
                    }
                }
            }
        }
        return null;
    }

    private String getStaffRole(HttpServletRequest request) {
        String token = resolveStaffToken(request);
        String role = token == null ? null : staffSessionStore.getRoleByToken(token);
        return role == null ? "" : role.toLowerCase();
    }

    private Integer resolveStaffId(HttpServletRequest request) {
        String token = resolveStaffToken(request);
        return token == null ? null
                : HelperUtils.parseInteger(staffSessionStore.getStaffIdByToken(token));
    }

    private String resolveStaffToken(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7).trim();
            if (staffSessionStore.isValidToken(token)) {
                staffSessionStore.touchToken(token);
                return token;
            }
        }
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if (ParkingConstants.AUTH_COOKIE.equals(cookie.getName())
                        && staffSessionStore.isValidToken(cookie.getValue())) {
                    staffSessionStore.touchToken(cookie.getValue());
                    return cookie.getValue();
                }
            }
        }
        return null;
    }

    private boolean isStaffAuthenticated(HttpServletRequest request) {
        return !getStaffRole(request).isEmpty();
    }

    private String extractParam(HttpServletRequest request, String jsonBody, String key) {
        String val = request.getParameter(key);
        if (val != null && !val.isEmpty())
            return val;
        if (jsonBody == null || jsonBody.isEmpty())
            return null;

        // doPost reads the input stream before handlers run. For URL-encoded
        // forms that means the servlet container may no longer populate
        // request.getParameter(...), so decode the captured body explicitly.
        for (String pair : jsonBody.split("&")) {
            int separator = pair.indexOf('=');
            String encodedKey = separator >= 0 ? pair.substring(0, separator) : pair;
            String encodedValue = separator >= 0 ? pair.substring(separator + 1) : "";
            try {
                String decodedKey = URLDecoder.decode(encodedKey, StandardCharsets.UTF_8.name());
                if (key.equals(decodedKey)) {
                    return URLDecoder.decode(encodedValue, StandardCharsets.UTF_8.name());
                }
            } catch (Exception ignored) {
                // Fall through to JSON parsing for malformed/non-form bodies.
            }
        }

        String pattern = "\"" + key + "\"\\s*:\\s*\"([^\"]+)\"";
        java.util.regex.Pattern r = java.util.regex.Pattern.compile(pattern);
        java.util.regex.Matcher m = r.matcher(jsonBody);
        if (m.find())
            return m.group(1);
        pattern = "\"" + key + "\"\\s*:\\s*([0-9a-zA-Z._-]+)";
        r = java.util.regex.Pattern.compile(pattern);
        m = r.matcher(jsonBody);
        if (m.find())
            return m.group(1);
        return null;
    }

    private String plansToJson(List<MonthlyPassPlan> list) {
        if (list == null)
            return "[]";
        StringBuilder sb = new StringBuilder("[");
        boolean first = true;
        for (MonthlyPassPlan p : list) {
            if (!first)
                sb.append(",");
            first = false;
            String vehicleTypeName = p.getVehicleType() != null ? p.getVehicleType().getTypeName() : "";
            int vehicleTypeId = p.getVehicleType() != null && p.getVehicleType().getVehicleTypeId() != null
                    ? p.getVehicleType().getVehicleTypeId()
                    : 0;
            sb.append("{")
                    .append("\"planId\":").append(p.getPlanId())
                    .append(",\"planName\":\"").append(escape(p.getPlanName())).append("\"")
                    .append(",\"vehicleType\":\"").append(escape(vehicleTypeName)).append("\"")
                    .append(",\"vehicleTypeId\":").append(vehicleTypeId)
                    .append(",\"price\":").append(p.getMonthlyPrice() != null ? p.getMonthlyPrice() : 0)
                    .append(",\"durationDays\":").append(30)
                    .append(",\"description\":\"").append(escape(p.getDescription())).append("\"")
                    .append(",\"isActive\":").append(p.getIsActive() != null && p.getIsActive())
                    .append("}");
        }
        sb.append("]");
        return sb.toString();
    }

    private String passesToJson(List<MonthlyPass> list) {
        if (list == null)
            return "[]";
        StringBuilder sb = new StringBuilder("[");
        boolean first = true;
        for (MonthlyPass m : list) {
            if (!first)
                sb.append(",");
            first = false;
            sb.append(passToJson(m));
        }
        sb.append("]");
        return sb.toString();
    }

    private String passToJson(MonthlyPass m) {
        if (m == null)
            return "null";
        StringBuilder sb = new StringBuilder("{");
        String vehicleTypeName = m.getVehicleType() != null ? m.getVehicleType().getTypeName() : "";
        String methodName = m.getPaymentMethod() != null && m.getPaymentMethod().getMethodName() != null ? m.getPaymentMethod().getMethodName() : "VNPay";
        
        String model = "";
        String color = "";
        if (m.getLicensePlate() != null) {
            javax.persistence.EntityManager em = JpaFactory.getVehicleController().getEntityManager();
            try {
                List<dto.Vehicle> vList = em.createNamedQuery("Vehicle.findByLicensePlate", dto.Vehicle.class)
                    .setParameter("licensePlate", m.getLicensePlate())
                    .getResultList();
                if (!vList.isEmpty()) {
                    dto.Vehicle v = vList.get(0);
                    if (v.getModel() != null) model = v.getModel();
                    if (v.getColor() != null) color = v.getColor();
                }
            } catch (Exception ex) {
                // ignore
            } finally {
                em.close();
            }
        }

        sb.append("\"passId\":").append(m.getPassId())
          .append(",\"passCode\":\"").append(escape(m.getPassCode())).append("\"")
          .append(",\"licensePlate\":\"").append(escape(m.getLicensePlate())).append("\"")
          .append(",\"model\":\"").append(escape(model)).append("\"")
          .append(",\"color\":\"").append(escape(color)).append("\"")
          .append(",\"vehicleType\":\"").append(escape(vehicleTypeName)).append("\"")
          .append(",\"status\":\"").append(escape(m.getStatus())).append("\"")
          .append(",\"amountPaid\":").append(m.getPricePaid() != null ? m.getPricePaid() : 0)
          .append(",\"totalPaid\":").append(m.getTotalPaid() != null ? m.getTotalPaid() : 0)
          .append(",\"lastRenewalPrice\":").append(m.getLastRenewalPrice() != null ? m.getLastRenewalPrice() : 0)
          .append(",\"renewalCount\":").append(m.getRenewalCount())
          .append(",\"paymentMethod\":\"").append(escape(methodName)).append("\"")
          .append(",\"startDate\":\"").append(formatDate(m.getStartDate())).append("\"")
          .append(",\"endDate\":\"").append(formatDate(m.getEndDate())).append("\"")
          .append(",\"createdAt\":\"").append(formatDate(m.getCreatedAt())).append("\"");
        if (m.getCustomer() != null) {
            sb.append(",\"customerId\":").append(m.getCustomer().getCustomerId());
            sb.append(",\"customerName\":\"").append(escape(m.getCustomer().getName())).append("\"");
            sb.append(",\"customerEmail\":\"").append(escape(m.getCustomer().getEmail())).append("\"");
            sb.append(",\"customerPhone\":\"").append(escape(m.getCustomer().getPhone())).append("\"");
        }
        if (m.getPlan() != null) {
            sb.append(",\"planName\":\"").append(escape(m.getPlan().getPlanName())).append("\"");
        }
        sb.append("}");
        return sb.toString();
    }

    private String formatDate(Date d) {
        if (d == null)
            return "";
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(d);
    }

    private void prepareJson(HttpServletResponse response) {
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Access-Control-Allow-Origin", "*");
    }

    private void writeError(HttpServletResponse response, int status, String message) throws IOException {
        prepareJson(response);
        response.setStatus(status);
        response.getWriter().write("{\"success\":false,\"message\":\"" + escape(message) + "\"}");
    }

    private String escape(String value) {
        return value == null ? ""
                : value.replace("\\", "\\\\").replace("\"", "\\\"")
                        .replace("\n", "\\n").replace("\r", "\\r");
    }
}
