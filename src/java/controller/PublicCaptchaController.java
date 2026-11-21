package controller;

import java.io.IOException;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import controller.payment.PaymentSupport;
import utils.CaptchaStore;
import utils.CaptchaStore.CaptchaInfo;
import utils.JsonResponse;

/**
 * Unified math CAPTCHA endpoint for all public forms (booking checkout, guest tracking,
 * customer registration, and guest feedback).
 *
 * <p>Endpoint:
 * <ul>
 *   <li>GET /api/v1/public/captcha — returns {@code captchaEnabled} and, when enabled, a fresh challenge</li>
 * </ul></p>
 */
@WebServlet(name = "PublicCaptchaController", urlPatterns = { "/api/v1/public/captcha" })
public class PublicCaptchaController extends BaseHttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected String getAllowedMethods() {
        return "GET, OPTIONS";
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        JsonResponse.prepare(response);
        utils.HelperUtils.setCorsHeaders(response, getAllowedMethods());
        if (!PaymentSupport.captchaEnabled()) {
            JsonResponse.ok(response, "captchaEnabled", Boolean.FALSE);
            return;
        }
        CaptchaInfo info = CaptchaStore.getInstance().generateCaptcha();
        JsonResponse.ok(response,
                "captchaEnabled", Boolean.TRUE,
                "captchaToken", JsonResponse.str(info.getToken()),
                "question", JsonResponse.str(info.getQuestion()));
    }
}
