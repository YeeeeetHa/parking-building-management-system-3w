package controller;

import java.io.IOException;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import controller.payment.PaymentSupport;
import utils.CaptchaStore.CaptchaInfo;

/**
 * Issues a math CAPTCHA challenge for the customer registration form.
 *
 * <p>Reuses the same session-free math CAPTCHA as the booking, feedback, and
 * tracking forms ({@link utils.CaptchaStore}) so visitors must prove they are
 * not a robot before creating an account.</p>
 */
@WebServlet(name = "CustomerAuthCaptchaController", urlPatterns = { "/api/v1/customer/auth/captcha" })
public class CustomerAuthCaptchaController extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        PaymentSupport.prepareJson(response);
        if (!PaymentSupport.captchaEnabled()) {
            response.getWriter().write("{\"success\":true,\"captchaEnabled\":false}");
            return;
        }
        CaptchaInfo info = utils.CaptchaStore.getInstance().generateCaptcha();
        response.getWriter().write("{\"success\":true,\"captchaEnabled\":true,\"captchaToken\":\""
                + PaymentSupport.escapeJson(info.getToken()) + "\",\"question\":\""
                + PaymentSupport.escapeJson(info.getQuestion()) + "\"}");
    }

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");
        response.setStatus(HttpServletResponse.SC_OK);
    }
}
