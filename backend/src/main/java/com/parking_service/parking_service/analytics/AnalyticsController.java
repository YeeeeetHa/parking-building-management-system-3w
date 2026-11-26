package com.parking_service.parking_service.analytics;

import com.parking_service.parking_service.analytics.AnalyticsService.AnalyticsFilter;
import com.parking_service.parking_service.analytics.AnalyticsService.DashboardResponse;
import com.parking_service.parking_service.analytics.AnalyticsService.ReportResponse;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Staff dashboard and historical report analytics endpoints.
 */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'STAFF', 'ATTENDANT')")
    @GetMapping("/dashboard/staff")
    public DashboardResponse staffDashboard(
            @RequestParam(name = "startDate", required = false) String startDate,
            @RequestParam(name = "endDate", required = false) String endDate,
            @RequestParam(name = "allTimes", required = false) String allTimes) {
        AnalyticsFilter filter = analyticsService.parseFilter(startDate, endDate, allTimes);
        return analyticsService.getDashboard(filter);
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @GetMapping("/reports")
    public ReportResponse reports(
            @RequestParam(name = "startDate", required = false) String startDate,
            @RequestParam(name = "endDate", required = false) String endDate,
            @RequestParam(name = "allTimes", required = false) String allTimes,
            @RequestParam(name = "compareMode", required = false) String compareMode,
            @RequestParam(name = "compareFirst", required = false) String compareFirst,
            @RequestParam(name = "compareSecond", required = false) String compareSecond) {
        AnalyticsFilter filter = analyticsService.parseFilter(startDate, endDate, allTimes);
        return analyticsService.getReport(filter, compareMode, compareFirst, compareSecond);
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @GetMapping("/reports/filters")
    public Map<String, Object> reportFilters() {
        return analyticsService.getFilterOptions();
    }
}
