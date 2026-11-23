package test;

import dao.AnalyticsFilter;
import java.time.LocalDate;

/** Pure unit checks for analytics filter validation; no database is required. */
public class AnalyticsFilterTest {

    private static int passed;
    private static int failed;

    public static void main(String[] args) {
        acceptsSupportedFilters();
        acceptsAllTimesRange();
        normalizesRevenueSource();
        rejectsInvalidRanges();
        rejectsInvalidIdentifiers();
        rejectsUnknownRevenueSource();

        System.out.println("AnalyticsFilterTest: " + passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    private static void acceptsAllTimesRange() {
        AnalyticsFilter filter = new AnalyticsFilter(
                LocalDate.of(1900, 1, 1), LocalDate.of(2026, 8, 18),
                null, null, null, null, null, true);
        expect(Boolean.TRUE, Boolean.valueOf(filter.isAllTimes()));
        expect(LocalDate.of(1900, 1, 1), filter.getStartDate());
    }

    private static void acceptsSupportedFilters() {
        AnalyticsFilter filter = new AnalyticsFilter(
                LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 31),
                Integer.valueOf(1), Integer.valueOf(2), Integer.valueOf(3), Integer.valueOf(4), "STANDARD_BOOKING");
        expect(Integer.valueOf(1), filter.getBuildingId());
        expect(Integer.valueOf(2), filter.getFloorId());
        expect(Integer.valueOf(3), filter.getAreaId());
        expect(Integer.valueOf(4), filter.getVehicleTypeId());
        expect("STANDARD_BOOKING", filter.getRevenueSource());
    }

    private static void normalizesRevenueSource() {
        AnalyticsFilter filter = new AnalyticsFilter(
                LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 1),
                null, null, null, " standard_booking ");
        expect("STANDARD_BOOKING", filter.getRevenueSource());
        AnalyticsFilter overdue = new AnalyticsFilter(
                LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 1),
                null, null, null, " overdue_fee ");
        expect("OVERDUE_FEE", overdue.getRevenueSource());
    }

    private static void rejectsInvalidRanges() {
        expectFailure(new Runnable() {
            @Override public void run() {
                new AnalyticsFilter(LocalDate.of(2026, 8, 2), LocalDate.of(2026, 8, 1),
                        null, null, null, null);
            }
        });
        expectFailure(new Runnable() {
            @Override public void run() {
                new AnalyticsFilter(LocalDate.of(2025, 1, 1), LocalDate.of(2026, 8, 1),
                        null, null, null, null);
            }
        });
    }

    private static void rejectsInvalidIdentifiers() {
        expectFailure(new Runnable() {
            @Override public void run() {
                new AnalyticsFilter(LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 1),
                        Integer.valueOf(0), null, null, null, null);
            }
        });
    }

    private static void rejectsUnknownRevenueSource() {
        expectFailure(new Runnable() {
            @Override public void run() {
                new AnalyticsFilter(LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 1),
                        null, null, null, "UNKNOWN_SOURCE");
            }
        });
    }

    private static void expect(Object expected, Object actual) {
        if (expected == null ? actual == null : expected.equals(actual)) passed++;
        else { failed++; System.err.println("Expected " + expected + " but got " + actual); }
    }

    private static void expectFailure(Runnable action) {
        try {
            action.run();
            failed++;
            System.err.println("Expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            passed++;
        }
    }
}
