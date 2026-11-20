package controller.payment;

import java.io.IOException;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import utils.CaptchaStore.CaptchaInfo;
import utils.JsonResponse;

/**
 * Issues a CAPTCHA challenge for the booking form.
 */
@WebServlet(name = "PaymentCaptchaController", urlPatterns = { "/api/v1/payment/captcha" })
public class PaymentCaptchaController extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        JsonResponse.prepare(response);
        if (!PaymentSupport.captchaEnabled()) {
            JsonResponse.ok(response, "captchaEnabled", Boolean.FALSE);
            return;
        }
        CaptchaInfo info = utils.CaptchaStore.getInstance().generateCaptcha();
        JsonResponse.ok(response, "captchaEnabled", Boolean.TRUE,
                "captchaToken", JsonResponse.str(info.getToken()),
                "question", JsonResponse.str(info.getQuestion()));
    }

    @Override
    protected void doOptions(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Access-Control-Allow-Origin", "*");
        response.setHeader("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        response.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");
        response.setStatus(HttpServletResponse.SC_OK);
    }
}
