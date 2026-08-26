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
            + "2. Search with your email address or license plate.\n"
            + "3. Your booking status (Pending Arrival, Checked In, Cancelled, "
            + "Checked Out, or Overdue), assigned zone and floor, and payment "
            + "details will appear.";

    public static final String ANSWER_CANCEL_REFUND =
            "You can cancel an active booking from Track Your Booking. "
            + "Refunds apply to VNPay online payments only:\n"
            + "  - A full refund (100%) applies when you cancel at least 24 "
            + "hours before your arrival time.\n"
            + "  - A partial refund (75%) applies for cancellations made less "
            + "than 24 hours before arrival.\n"
            + "Cash-at-booth bookings have no prepaid amount and are not "
            + "refunded. If you need help with a payment or refund, use "
            + "Report an Issue so staff can review it.";

    public static final String ANSWER_PRICING =
            "Parking rates are per vehicle type and are the same at any time "
            + "of day, any day of the week:\n"
            + "  Motorbike: 4,000 VND first hour + 3,000 VND each next hour "
            + "(max 20,000/day)\n"
            + "  Sedan: 6,000 VND first hour + 5,000 VND each next hour "
            + "(max 40,000/day)\n"
            + "  SUV: 7,000 VND first hour + 6,000 VND each next hour "
            + "(max 50,000/day)\n"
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
            + "Check Parking Status for current availability.";

    public static final String ANSWER_BOOKING =
            "To book a parking space:\n"
            + "1. Open Book a Slot.\n"
            + "2. Choose Motorbike, Sedan, or SUV.\n"
            + "3. Select your arrival and expected departure time.\n"
            + "4. Choose an available slot.\n"
            + "5. Enter your details and select Cash or VNPay to confirm.\n"
            + "VNPay bookings can be cancelled before arrival: a full refund "
            + "applies at least 24 hours ahead, otherwise a 75% partial "
            + "refund. Monthly passes and walk-in bookings at the gate are "
            + "also available.";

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

    /**
     * Builds the Privacy Policy answer for the chatbox, reflecting the
     * configurable gate image retention period read from the system config
     * ({@code FACE_IMAGE_RETENTION_DAYS}; defaults to 30 days when unset).
     *
     * @param configDao the system config DAO used to read the retention setting
     * @return the privacy policy answer text
     */
    public static String buildPrivacyPolicyAnswer(SystemConfigJpaController configDao) {
        int retentionDays = 30;
        if (configDao != null) {
            try {
                String value = configDao.getValue("FACE_IMAGE_RETENTION_DAYS");
                if (value != null && !value.trim().isEmpty()) {
                    retentionDays = Integer.parseInt(value.trim());
                }
            } catch (Exception ignored) {
                // fall back to the default 30 days
            }
        }

        return "SmartParking's Privacy Policy (last updated July 18, 2026) explains "
            + "what information we handle and why.\n"
            + "Information we collect: contact and account details (name, email, "
            + "login), vehicle and parking details (license plate, vehicle type, "
            + "selected slot, entry and exit times, ticket status, booking "
            + "history), transaction details (amount, payment method, status), "
            + "support content (feedback, issue reports), technical information "
            + "(browser/device data, access logs), and gate security imagery (a "
            + "face photo at check-in and an exit photo at check-out used as "
            + "parking-session evidence).\n"
            + "How we use it: create and manage bookings and tickets, calculate "
            + "fees and process payments, verify identities and protect security, "
            + "respond to support requests, and maintain audit records.\n"
            + "Sharing: we do not sell your personal information. We may share "
            + "limited data with service providers (payment, authentication, email, "
            + "security, infrastructure, support) and disclose when required by law.\n"
            + "Retention: we keep information only as long as needed for parking "
            + "operations, transactions, security, and legal obligations. Gate face "
            + "and exit photos are automatically deleted after the configured "
            + "retention period (currently " + retentionDays + " days).\n"
            + "Your choices: request access, correction, or deletion where "
            + "applicable, or raise a privacy concern. Contact us at 0813 583 888 "
            + "or E2a-7 D1 Street, High-Tech Park, Thu Duc, Ho Chi Minh City.";
    }

    public static final String ANSWER_TERMS_OF_SERVICE =
            "SmartParking's Terms of Service (last updated July 18, 2026) describe "
            + "the rules for using the service.\n"
            + "Acceptance: by using SmartParking you agree to these terms and our "
            + "Privacy Policy. Parking facility rules and posted safety "
            + "instructions also apply while on site.\n"
            + "Accounts: provide accurate, current information and safeguard your "
            + "account; notify us promptly of any suspected unauthorized use.\n"
            + "Bookings and tickets: bookings depend on live slot availability and "
            + "are confirmed only when the system issues a valid booking or ticket. "
            + "Your QR code is unique to your session, so do not share or alter it. "
            + "Park in your assigned slot and follow entry and exit instructions.\n"
            + "Prices and payments: fees use the applicable vehicle type, duration, "
            + "pricing rules, and displayed caps. You agree to pay the final amount "
            + "at checkout. Digital payments are processed by a third-party "
            + "provider. Refunds are reviewed based on the transaction record.\n"
            + "Acceptable use: no false information, no duplicating or tampering "
            + "with QR codes or tickets, no unauthorized access, no disrupting the "
            + "website, payment flow, gate equipment, sensors, or security systems, "
            + "and no unlawful, unsafe, or fraudulent activity.\n"
            + "Availability: service may be interrupted by maintenance, network "
            + "issues, equipment faults, or events outside our control; access may "
            + "be restricted to protect users or investigate misuse.\n"
            + "Responsibility: you are responsible for your vehicle and belongings; "
            + "SmartParking is not liable for indirect losses or events outside its "
            + "reasonable control.\n"
            + "Changes and contact: terms may be updated, and continued use means the "
            + "revised terms apply. Contact 0813 583 888 or E2a-7 D1 Street, "
            + "High-Tech Park, Thu Duc, Ho Chi Minh City.";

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
            + "feedback, vehicle types, the privacy policy, the terms of "
            + "service, or parking in general), answer "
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
            kb.append(vtName).append(": 1st hr ").append(r.getFirstHourPrice())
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
            kb.append("refund policy: VNPay cancellations refund ")
              .append(configDao.getValue("REFUND_FULL_PERCENT")).append("% when cancelled at least ")
              .append(configDao.getValue("REFUND_FULL_REFUND_HOURS")).append(" h before arrival, otherwise ")
              .append(configDao.getValue("REFUND_PARTIAL_PERCENT")).append("%, ");
            kb.append("max overdue ").append(configDao.getValue("MAX_OVERDUE_DAYS")).append(" days, ");
            kb.append("booking lead ").append(configDao.getValue("BOOKING_LEAD_MINUTES")).append(" min. ");
        } catch (Exception ignored) {
            kb.append("see website for details. ");
        }

        // ── Privacy Policy & Terms of Service (static content, dynamic retention) ──
        kb.append("PRIVACY POLICY: ").append(buildPrivacyPolicyAnswer(configDao)).append(" ");
        kb.append("TERMS OF SERVICE: ").append(ANSWER_TERMS_OF_SERVICE).append(" ");

        return kb.toString();
    }

    private AIChatboxContent() {
        // utility class — no instantiation
    }
}
