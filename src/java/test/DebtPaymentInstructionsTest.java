package test;

import dto.OverstayDebt;
import java.math.BigDecimal;
import utils.DebtPaymentInstructions;
import utils.QrCodePng;

public class DebtPaymentInstructionsTest {
    public static void main(String[] args) throws Exception {
        OverstayDebt guestDebt = new OverstayDebt(Integer.valueOf(2));
        guestDebt.setBookingId(Integer.valueOf(301));
        guestDebt.setTicketId(Integer.valueOf(91));
        guestDebt.setCustomerName("Walk-in Customer");
        guestDebt.setCustomerEmail("guest@example.com");
        guestDebt.setLicensePlate("60-AA 73218");
        guestDebt.setAmount(new BigDecimal("14000"));
        guestDebt.setStatus("BLACKLISTED");

        expect(true, DebtPaymentInstructions.isEligible(guestDebt));
        expect("SP-DEBT-2", DebtPaymentInstructions.reference(guestDebt));
        expect(true, DebtPaymentInstructions.reason(guestDebt).contains("Booking #301"));
        expect(true, QrCodePng.generate(DebtPaymentInstructions.qrPayload(guestDebt), 2, 1).length > 0);

        guestDebt.setCustomerId(Integer.valueOf(10));
        expect(true, DebtPaymentInstructions.isEligible(guestDebt));
        guestDebt.setCustomerEmail(null);
        expect(false, DebtPaymentInstructions.isEligible(guestDebt));
        System.out.println("DebtPaymentInstructionsTest: PASS");
    }

    private static void expect(boolean expected, boolean actual) {
        if (expected != actual) {
            throw new AssertionError("Expected " + expected + " but got " + actual);
        }
    }

    private static void expect(String expected, String actual) {
        if (!expected.equals(actual)) {
            throw new AssertionError("Expected " + expected + " but got " + actual);
        }
    }
}
