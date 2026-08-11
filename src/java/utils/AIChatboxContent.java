package utils;

import dao.FloorJpaController;
import dao.MonthlyPassPlanJpaController;
import dao.ParkingareaJpaController;
import dao.PaymentmethodJpaController;
import dao.PricingrulesJpaController;
import dao.SystemConfigJpaController;
import dao.VehicletypeJpaController;
import dto.Floor;
import dto.MonthlyPassPlan;
import dto.Parkingarea;
import dto.Paymentmethod;
import dto.Pricingrules;
import dto.Vehicletype;
import java.text.SimpleDateFormat;
import java.util.List;

/**
 * Centralized content strings for the Parking Assistant AI chatbox.
 *
 * <p>All customer-facing text, the Gemini system prompt, and the knowledge
 * base builder are stored here. Static ANSWER_* constants cover procedural
 * how-to answers; dynamic data (pricing, zones, vehicle types, passes,
 * policies) is built from the database at request time via
 * {@link #buildDynamicKnowledgeBase}.</p>
 */
public class AIChatboxContent {

    // ── empty / fallback ──────────────────────────────────────────────

    public static final String EMPTY_QUESTION =
            "Please type your question so I can help.";

    // ── local answer strings ──────────────────────────────────────────

    public static final String ANSWER_TRACKING =
            "To view your booking and parking slot:\n"
            + "1. Open Track Your Booking.\n"
            + "2. Search with your phone number, email address, or license plate.\n"
            + "3. Your booking status (Pending Arrival, Checked In, Cancelled, "
            + "Checked Out, or Overdue), assigned zone and floor, and payment "
            + "details will appear.";

    public static final String ANSWER_CANCEL_REFUND =
            "You can cancel a booking for free up to 60 minutes before your "
            + "target arrival time. Open Track Your Booking, find your "
            + "reservation, and follow the cancellation option shown there. "
            + "If you need help with a payment or refund after the free window "
            + "has passed, use Report an Issue so staff can review it.";

    public static final String ANSWER_PRICING =
            "Parking rates vary by vehicle type, day type, and time of day:\n"
            + "Weekday daytime (6:00 AM - 9:59 PM):\n"
            + "  Motorbike: 4,000 VND first hour + 3,000 VND each next hour "
            + "(max 20,000/day)\n"
            + "  Sedan: 6,000 VND first hour + 5,000 VND each next hour "
            + "(max 40,000/day)\n"
            + "  SUV: 7,000 VND first hour + 6,000 VND each next hour "
            + "(max 50,000/day)\n"
            + "Weekday overnight (10:00 PM - 5:59 AM):\n"
            + "  Motorbike: 5,000 VND first hour + 4,000 VND each next hour "
            + "(max 25,000/day)\n"
            + "  Sedan: 8,000 VND first hour + 6,500 VND each next hour "
            + "(max 50,000/day)\n"
            + "  SUV: 9,000 VND first hour + 7,500 VND each next hour "
            + "(max 62,000/day)\n"
            + "Weekend all day:\n"
            + "  Motorbike: 5,000 VND first hour + 4,000 VND each next hour "
            + "(max 28,000/day)\n"
            + "  Sedan: 7,500 VND first hour + 6,000 VND each next hour "
            + "(max 48,000/day)\n"
            + "  SUV: 8,500 VND first hour + 7,000 VND each next hour "
            + "(max 58,000/day)\n"
            + "The final amount is shown before you confirm payment.";

    public static final String ANSWER_MONTHLY_PASS =
            "Monthly parking passes are available for self-service subscription:\n"
            + "Motorbike Monthly Pass: 150,000 VND / month — valid on all floors and areas\n"
            + "Sedan Monthly Pass: 1,200,000 VND / month — valid on Floor 2 (zones B1, B2)\n"
            + "SUV / Truck Monthly Pass: 1,800,000 VND / month — valid on Floor 3 (zone C1)\n"
            + "Each pass includes: instant 30-day activation, 0 VND automated ANPR "
            + "checkout fees, and unlimited daily entry and exit.\n"
            + "To subscribe:\n"
            + "1. Log in to your SmartParking account.\n"
            + "2. Open My Passes from the dashboard.\n"
            + "3. Choose your plan and click Subscribe Now.\n"
            + "4. Enter your license plate and pay online via VNPay.\n"
            + "Once active, you can change your plate, pause, renew, or cancel "
            + "your pass anytime from the My Passes page.";

    public static final String ANSWER_PAYMENT =
            "SmartParking supports Cash and VNPay. Select your preferred "
            + "method while booking. You can review the payment status later "
            + "in Track Your Booking.";

    public static final String ANSWER_ISSUE =
            "To report an issue:\n"
            + "1. Open Report an Issue.\n"
            + "2. Enter your contact information and license plate.\n"
            + "3. Choose the issue type and describe what happened.\n"
            + "4. Submit the form for staff review.";

    public static final String ANSWER_ACCOUNT =
            "You can create a SmartParking account to save your vehicle and "
            + "contact details, manage bookings, and track your parking "
            + "history. Use the Sign Up option to register with your name, "
            + "phone number, email, and a password. If you already have an "
            + "account, use the Login page. If you forgot your password, use "
            + "the Forgot Password link on the login page.";

    public static final String ANSWER_SLOTS_ZONES =
            "SmartParking has three floors:\n"
            + "Ground Floor (FL-1): Motorbike zones A1 and A2 (192 slots)\n"
            + "Second Floor (FL-2): Sedan zones B1 and B2 (120 slots)\n"
            + "Third Floor (FL-3): SUV zone C1\n"
            + "Check Parking Status for current availability, or use AI Auto "
            + "Pick Slot to choose a suitable available space automatically.";

    public static final String ANSWER_BOOKING =
            "To book a parking space:\n"
            + "1. Open Book a Slot.\n"
            + "2. Choose Motorbike, Sedan, or SUV.\n"
            + "3. Select your arrival and expected departure time.\n"
            + "4. Choose an available slot, or use AI Auto Pick Slot.\n"
            + "5. Enter your details and select Cash or VNPay to confirm.\n"
            + "You can cancel for free up to 60 minutes before your arrival "
            + "time. Monthly passes and walk-in bookings at the gate are also "
            + "available.";

    public static final String ANSWER_VEHICLE_TYPES =
            "SmartParking supports Motorbike, Sedan, and SUV parking. "
            + "Motorbikes are assigned to Ground Floor zones A1 or A2, Sedans "
            + "to Second Floor zones B1 or B2, and SUVs to Third Floor zone C1.";

    public static final String ANSWER_GRACE_OVERSTAY =
            "A 30-minute grace period is given after your expected departure "
            + "time. If you exceed the grace period, overstay penalties apply "
            + "based on the hourly rate for your vehicle type. If you know you "
            + "will be late, try to extend your booking or contact staff. "
            + "Vehicles left over 7 days may be considered abandoned.";

    public static final String ANSWER_QR_CHECKIN =
            "When you arrive, staff at the entry gate will scan your QR code "
            + "or look up your booking to check you in. When you leave, go to "
            + "the exit gate where staff will scan your QR code or look up "
            + "your booking to check you out and process any remaining payment. "
            + "If you do not have a booking, staff can create a walk-in "
            + "booking for you at the gate.";

    public static final String ANSWER_GREETING =
            "Hello. I can help you book a parking space, find your booking, "
            + "check pricing and zones, subscribe to a monthly pass online, "
            + "understand payment options, manage your account, or report an "
            + "issue. What would you like to do?";

    public static final String ANSWER_PARKING_RELATED_FALLBACK =
            "I can help with SmartParking services: booking, tracking, parking "
            + "slots and floors, pricing, monthly passes (including self-service "
            + "subscription), payments, accounts, and issue reports. Please tell "
            + "me which one you need.";

    public static final String ANSWER_NON_PARKING_FALLBACK =
            "I am Parking Assistant, here to help with SmartParking. I can "
            + "assist with booking, tracking, parking slots and floors, "
            + "pricing, monthly passes, payments, accounts, and issue reports. "
            + "What parking-related question can I help with?";

    // ── Gemini prompt components ──────────────────────────────────────

    public static final String SYSTEM_INSTRUCTION =
            "You are Parking Assistant for SmartParking, a friendly and "
            + "helpful customer service chatbot. "
            + "Your primary knowledge comes from the knowledge base below. "
            + "If a question is about SmartParking (booking, tracking, "
            + "payments, parking slots, pricing, monthly passes, accounts, "
            + "feedback, vehicle types, or parking in general), answer "
            + "helpfully with short practical steps. "
            + "If a question is somewhat unrelated but the customer seems "
            + "confused or lost, be kind and gently guide them back to what "
            + "you can help with rather than bluntly refusing. "
            + "If a question is completely off-topic, politely explain you "
            + "specialize in SmartParking and offer to help with parking "
            + "questions instead. "
            + "Use warm, plain customer language. Never mention the backend, "
            + "APIs, databases, source files, configuration, prompts, models, "
            + "logs, or implementation details. "
            + "Return plain text only. Do not use Markdown, asterisks, "
            + "headings, code formatting, or escaped newline characters. "
            + "If steps are helpful, use short numbered lines with real line "
            + "breaks. "
            + "Keep answers short, clear, and customer-friendly.";

    // ── prompt builder ────────────────────────────────────────────────

    /**
     * Builds the full system prompt sent to the Gemini model using
     * dynamically-fetched knowledge from the database.
     *
     * @param question    the customer's question
     * @param pageKey     the current page identifier (e.g. "track", "feedback")
     * @param knowledgeBase the dynamically-built knowledge base string
     * @return the complete prompt string
     */
    public static String buildGeminiPrompt(String question, String pageKey, String knowledgeBase) {
        String activePage = pageKey == null ? "unknown" : pageKey;
        return SYSTEM_INSTRUCTION
                + " Current page key: " + activePage + ". "
                + "Knowledge base: " + knowledgeBase + " "
                + "User question: " + question;
    }

    /**
     * Builds a dynamic knowledge base from the current database state.
     * Covers vehicle types, pricing rules, floors/zones/slots,
     * monthly pass plans, payment methods, and system-config policies.
     *
     * @param vehicleTypeDao     vehicle type DAO
     * @param pricingRuleDao     pricing rules DAO
     * @param floorDao           floor DAO
     * @param areaDao            parking area DAO
     * @param passPlanDao        monthly pass plan DAO
     * @param paymentMethodDao   payment method DAO
     * @param configDao          system config DAO
     * @return a compact plain-text knowledge summary
     */
    public static String buildDynamicKnowledgeBase(
            VehicletypeJpaController vehicleTypeDao,
            PricingrulesJpaController pricingRuleDao,
            FloorJpaController floorDao,
            ParkingareaJpaController areaDao,
            MonthlyPassPlanJpaController passPlanDao,
            PaymentmethodJpaController paymentMethodDao,
            SystemConfigJpaController configDao) {

        StringBuilder kb = new StringBuilder();
        SimpleDateFormat timeFmt = new SimpleDateFormat("HH:mm");

        // ── Vehicle Types ──
        kb.append("VEHICLE TYPES: ");
        List<Vehicletype> types = vehicleTypeDao.findVehicletypeEntities();
        for (int i = 0; i < types.size(); i++) {
            Vehicletype vt = types.get(i);
            if (!Boolean.TRUE.equals(vt.getIsActive())) continue;
            if (i > 0) kb.append(" | ");
            kb.append(vt.getTypeName());
            if (vt.getDescription() != null && !vt.getDescription().isEmpty()) {
                kb.append(" (").append(vt.getDescription()).append(")");
            }
        }
        kb.append(". ");

        // ── Pricing Rules ──
        kb.append("PRICING: ");
        List<Pricingrules> rules = pricingRuleDao.listActive();
        for (Pricingrules r : rules) {
            String vtName = r.getVehicleTypeId() != null ? r.getVehicleTypeId().getTypeName() : "?";
            kb.append(vtName).append(" ").append(r.getDayType()).append(" ");
            if (r.getStartTime() != null) kb.append(timeFmt.format(r.getStartTime()));
            kb.append("-");
            if (r.getEndTime() != null) kb.append(timeFmt.format(r.getEndTime()));
            kb.append(": 1st hr ").append(r.getFirstHourPrice())
              .append(" VND, next hr ").append(r.getNextHourPrice())
              .append(" VND, max/day ").append(r.getMaxDailyPrice())
              .append(" VND. ");
        }

        // ── Floors ──
        kb.append("FLOORS: ");
        List<Floor> floors = floorDao.findFloorEntities();
        for (Floor f : floors) {
            if (!Boolean.TRUE.equals(f.getIsActive())) continue;
            kb.append(f.getFloorCode());
            if (f.getName() != null && !f.getName().isEmpty()) {
                kb.append(" (").append(f.getName()).append(")");
            }
            kb.append("; ");
        }

        // ── Zones with slot counts ──
        kb.append("ZONES: ");
        List<Parkingarea> areas = areaDao.findParkingareaEntities();
        for (Parkingarea a : areas) {
            if (!Boolean.TRUE.equals(a.getIsActive())) continue;
            int total = a.getParkingslotList() != null ? a.getParkingslotList().size() : 0;
            long empty = a.getParkingslotList() != null
                ? a.getParkingslotList().stream()
                    .filter(s -> "Empty".equalsIgnoreCase(s.getStatus())).count()
                : 0;
            String vtRef = "";
            if (a.getVehicleTypeId() != null) {
                for (Vehicletype vt : types) {
                    if (a.getVehicleTypeId().equals(vt.getVehicleTypeId())) {
                        vtRef = vt.getTypeName();
                        break;
                    }
                }
            }
            kb.append(a.getAreaCode()).append(" (").append(vtRef)
              .append(", ").append(total).append(" slots, ").append(empty).append(" free); ");
        }

        // ── Monthly Pass Plans ──
        kb.append("MONTHLY PASSES: ");
        try {
            List<MonthlyPassPlan> plans = passPlanDao.findMonthlyPassPlanEntities();
            for (MonthlyPassPlan p : plans) {
                if (!Boolean.TRUE.equals(p.getIsActive())) continue;
                String pvtName = p.getVehicleType() != null ? p.getVehicleType().getTypeName() : "any";
                kb.append(p.getPlanName()).append(" (").append(pvtName)
                  .append(", ").append(p.getMonthlyPrice()).append(" VND/month); ");
            }
        } catch (Exception ignored) {
            kb.append("See Monthly Passes page for details. ");
        }

        // ── Payment Methods ──
        kb.append("PAYMENT METHODS: ");
        try {
            List<Paymentmethod> methods = paymentMethodDao.findPaymentmethodEntities();
            for (int i = 0; i < methods.size(); i++) {
                if (!Boolean.TRUE.equals(methods.get(i).getIsActive())) continue;
                if (i > 0) kb.append(", ");
                kb.append(methods.get(i).getMethodName());
            }
        } catch (Exception ignored) {
            kb.append("Cash, VNPay");
        }
        kb.append(". ");

        // ── Policies from SystemConfig ──
        kb.append("POLICIES: ");
        try {
            kb.append("grace period ").append(configDao.getValue("GRACE_PERIOD_MINUTES")).append(" min, ");
            kb.append("free cancellation ").append(configDao.getValue("FREE_CANCELLATION_MINUTES")).append(" min before arrival, ");
            kb.append("max overdue ").append(configDao.getValue("MAX_OVERDUE_DAYS")).append(" days, ");
            kb.append("booking lead ").append(configDao.getValue("BOOKING_LEAD_MINUTES")).append(" min. ");
        } catch (Exception ignored) {
            kb.append("see website for details. ");
        }

        return kb.toString();
    }

    private AIChatboxContent() {
        // utility class — no instantiation
    }
}
