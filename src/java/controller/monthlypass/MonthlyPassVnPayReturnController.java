package controller.monthlypass;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import dto.MonthlyPass;
import utils.VNPayService;

/**
 * VNPay return/callback for monthly-pass purchase and renewal.
 */
@WebServlet(name = "MonthlyPassVnPayReturnController",
        urlPatterns = { "/api/v1/callbacks/vnpay/monthly-passes" })
public class MonthlyPassVnPayReturnController extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        MonthlyPassSupport.passDao().updateStatusForExpiredPasses();
        try {
            Map<String, String> params = new HashMap<String, String>();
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
                if ("00".equals(responseCode) && "00".equals(params.get("vnp_TransactionStatus"))) {
                    long returnedAmount = amountStr != null ? Long.parseLong(amountStr) : -1L;
                    BigDecimal bdAmount = new BigDecimal(returnedAmount / 100);
                    if (txnRef.startsWith("RN")) {
                        boolean settled = MonthlyPassSupport.passDao().settleVnpayRenewal(txnRef, bdAmount);
                        if (settled) {
                            response.sendRedirect(MonthlyPassSupport.getFrontendUrl()
                                    + "/customer/my-passes?result=renew-success");
                            return;
                        }
                    } else {
                        MonthlyPass pass = MonthlyPassSupport.passDao().findByVnpayTxnRef(txnRef);
                        if (pass != null) {
                            if ("PENDING_PAYMENT".equals(pass.getStatus())) {
                                boolean settled = MonthlyPassSupport.passDao().settleVnpay(txnRef, bdAmount);
                                if (settled) {
                                    response.sendRedirect(MonthlyPassSupport.getFrontendUrl()
                                            + "/customer/my-passes?result=success");
                                    return;
                                }
                            } else {
                                boolean settled = MonthlyPassSupport.passDao().settleVnpayRenewal(txnRef, bdAmount);
                                if (settled) {
                                    response.sendRedirect(MonthlyPassSupport.getFrontendUrl()
                                            + "/customer/my-passes?result=renew-success");
                                    return;
                                }
                            }
                        }
                    }
                } else {
                    MonthlyPassSupport.passDao().failPendingVnpay(txnRef);
                    MonthlyPassSupport.passDao().failPendingVnpayRenewal(txnRef);
                }
            }
            response.sendRedirect(MonthlyPassSupport.getFrontendUrl() + "/customer/my-passes?result=failed");
        } catch (Exception e) {
            response.sendRedirect(MonthlyPassSupport.getFrontendUrl() + "/customer/my-passes?result=failed");
        }
    }
}
