package utils;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Pure, database-free parking fee calculator. A caller supplies an immutable
 * price snapshot, so historical tickets never depend on a later tariff edit.
 */
public final class FeeCalculator {

    private FeeCalculator() {
    }

    public static Result calculate(Snapshot snapshot, long durationMinutes,
            BigDecimal peakSurcharge, BigDecimal overdueFee,
            BigDecimal discount, BigDecimal minimumFee) {
        if (snapshot == null) {
            throw new IllegalArgumentException("Price snapshot is required.");
        }
        int roundingMinutes = snapshot.roundingMinutes > 0 ? snapshot.roundingMinutes : 60;
        long safeMinutes = Math.max(1L, durationMinutes);
        long roundedMinutes = ((safeMinutes + roundingMinutes - 1L) / roundingMinutes) * roundingMinutes;
        int billedHours = (int) Math.max(1L, (roundedMinutes + 59L) / 60L);

        int fullDays = billedHours / 24;
        int remainingHours = billedHours % 24;
        BigDecimal dailyAmount = snapshot.maxDailyPrice.multiply(BigDecimal.valueOf(fullDays));
        BigDecimal withinDay = chargeWithinDay(remainingHours, snapshot);
        BigDecimal parkingAmount = dailyAmount.add(withinDay);

        BigDecimal baseFee = billedHours > 0 ? snapshot.firstHourPrice : BigDecimal.ZERO;
        BigDecimal extraHoursFee = parkingAmount.subtract(baseFee).max(BigDecimal.ZERO);
        BigDecimal peak = nonNegative(peakSurcharge);
        BigDecimal overdue = nonNegative(overdueFee);
        BigDecimal appliedDiscount = nonNegative(discount);
        BigDecimal minimum = nonNegative(minimumFee);
        if (minimum.compareTo(new BigDecimal("10000")) < 0) {
            minimum = new BigDecimal("10000");
        }
        BigDecimal beforeMinimum = parkingAmount.add(peak).add(overdue).subtract(appliedDiscount)
                .max(BigDecimal.ZERO);
        BigDecimal minimumAdjustment = beforeMinimum.compareTo(minimum) < 0
                ? minimum.subtract(beforeMinimum) : BigDecimal.ZERO;

        Result result = new Result();
        result.baseFee = baseFee;
        result.extraHoursFee = extraHoursFee;
        result.dailyAmount = dailyAmount;
        result.parkingAmount = parkingAmount;
        result.peakSurcharge = peak;
        result.overdueFee = overdue;
        result.discount = appliedDiscount;
        result.minimumFeeAdjustment = minimumAdjustment;
        result.finalAmount = beforeMinimum.add(minimumAdjustment).setScale(0, RoundingMode.HALF_UP);
        result.billedHours = billedHours;
        result.billedDays = fullDays;
        result.roundedMinutes = roundedMinutes;
        return result;
    }

    private static BigDecimal chargeWithinDay(int hours, Snapshot snapshot) {
        if (hours <= 0) {
            return BigDecimal.ZERO;
        }
        BigDecimal uncapped = snapshot.firstHourPrice;
        if (hours > 1) {
            uncapped = uncapped.add(snapshot.nextHourPrice.multiply(BigDecimal.valueOf(hours - 1L)));
        }
        return uncapped.min(snapshot.maxDailyPrice);
    }

    private static BigDecimal nonNegative(BigDecimal value) {
        return value == null || value.signum() < 0 ? BigDecimal.ZERO : value;
    }

    /** Immutable tariff values copied to a payment when the booking is confirmed. */
    public static final class Snapshot {
        public final Integer ruleId;
        public final int revision;
        public final BigDecimal firstHourPrice;
        public final BigDecimal nextHourPrice;
        public final BigDecimal maxDailyPrice;
        public final int roundingMinutes;

        public Snapshot(Integer ruleId, int revision, BigDecimal firstHourPrice,
                BigDecimal nextHourPrice, BigDecimal maxDailyPrice, int roundingMinutes) {
            this.ruleId = ruleId;
            this.revision = Math.max(1, revision);
            this.firstHourPrice = nonNegative(firstHourPrice).max(new BigDecimal("10000"));
            this.nextHourPrice = nonNegative(nextHourPrice).max(new BigDecimal("10000"));
            BigDecimal fallbackCap = this.firstHourPrice.add(
                    this.nextHourPrice.multiply(BigDecimal.valueOf(23L)));
            this.maxDailyPrice = maxDailyPrice == null || maxDailyPrice.compareTo(new BigDecimal("10000")) < 0
                    ? fallbackCap : maxDailyPrice;
            this.roundingMinutes = roundingMinutes > 0 ? roundingMinutes : 60;
        }
    }

    /** Detailed monetary result stored on the payment row. */
    public static final class Result {
        public BigDecimal baseFee = BigDecimal.ZERO;
        public BigDecimal extraHoursFee = BigDecimal.ZERO;
        public BigDecimal dailyAmount = BigDecimal.ZERO;
        public BigDecimal parkingAmount = BigDecimal.ZERO;
        public BigDecimal peakSurcharge = BigDecimal.ZERO;
        public BigDecimal overdueFee = BigDecimal.ZERO;
        public BigDecimal discount = BigDecimal.ZERO;
        public BigDecimal minimumFeeAdjustment = BigDecimal.ZERO;
        public BigDecimal finalAmount = BigDecimal.ZERO;
        public int billedHours;
        public int billedDays;
        public long roundedMinutes;
    }
}
