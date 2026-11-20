package controller.booking;

import java.io.IOException;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import controller.BaseHttpServlet;
import controller.payment.PaymentSupport;
import utils.CaptchaStore.CaptchaInfo;
import utils.JsonResponse;

/**
 * Issues a math CAPTCHA challenge for guest booking tracking lookups.
 *
 * <p>Reuses the same session-free math CAPTCHA as the booking/payment and
 * feedback forms ({@link utils.CaptchaStore}) so guests must prove they are
 * not a robot before requesting a tracking OTP.</p>
 */
@WebServlet(name = "BookingTrackCaptchaController", urlPatterns = { "/api/v1/bookings/track/captcha" })
public class BookingTrackCaptchaController extends BaseHttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (!PaymentSupport.captchaEnabled()) {
            JsonResponse.ok(response, "captchaEnabled", Boolean.FALSE);
            return;
        }
        CaptchaInfo info = utils.CaptchaStore.getInstance().generateCaptcha();
        JsonResponse.ok(response, "captchaEnabled", Boolean.TRUE,
                "captchaToken", JsonResponse.str(info.getToken()),
                "question", JsonResponse.str(info.getQuestion()));
    }

    @Override protected String getAllowedMethods() { return "GET, POST, OPTIONS"; }
}
