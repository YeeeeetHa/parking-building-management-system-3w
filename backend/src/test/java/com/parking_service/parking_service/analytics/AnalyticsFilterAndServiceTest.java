package com.parking_service.parking_service.analytics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import com.parking_service.parking_service.analytics.AnalyticsService.AnalyticsFilter;
import com.parking_service.parking_service.analytics.AnalyticsService.ReportResponse;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class AnalyticsFilterAndServiceTest {

    private final AnalyticsService analyticsService = new AnalyticsService(mock(AnalyticsRepository.class));

    @Test
    void defaultsToThirtyDayRange() {
        AnalyticsFilter filter = analyticsService.parseFilter(null, null, null);
        LocalDate today = LocalDate.now();
        assertThat(filter.endDate()).isEqualTo(today);
        assertThat(filter.startDate()).isEqualTo(today.minusDays(29));
        assertThat(filter.allTimes()).isFalse();
    }

    @Test
    void supportsAllTimesRange() {
        AnalyticsFilter filter = analyticsService.parseFilter(null, null, "true");
        assertThat(filter.allTimes()).isTrue();
        assertThat(filter.startDate()).isEqualTo(LocalDate.of(1900, 1, 1));
        assertThat(filter.endDate()).isEqualTo(LocalDate.of(2099, 12, 31));
    }

    @Test
    void rejectsInvalidDatesAndOversizedRange() {
        assertThatThrownBy(() -> analyticsService.parseFilter("2026/01/01", "2026-01-10", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("YYYY-MM-DD");

        assertThatThrownBy(() -> analyticsService.parseFilter("2026-02-01", "2026-01-01", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("after end date");

        assertThatThrownBy(() -> analyticsService.parseFilter("2025-01-01", "2026-06-01", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("366 days");
    }

    @Test
    void reportIncludesComparisonAndTotalServedAlias() {
        AnalyticsFilter filter = new AnalyticsFilter(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 10), false);
        ReportResponse report = analyticsService.getReport(filter, "month", "2026-10", "2026-11");
        assertThat(report.totalServed()).isZero();
        assertThat(report.selectedComparison()).hasSize(2);
        assertThat(report.selectedComparison().get(0).month()).isEqualTo("2026-10");
        assertThat(report.selectedComparison().get(1).period()).isEqualTo("2026-11");
    }
}
