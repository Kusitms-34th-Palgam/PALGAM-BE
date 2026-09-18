package com.palgam.api.dashboard;

import com.palgam.api.dashboard.dto.DashboardTrendsResponse;
import com.palgam.api.dashboard.dto.TrendPeriod;
import com.palgam.application.dashboard.DashboardTrendsService;
import com.palgam.global.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dashboard")
@Tag(name = "Dashboard", description = "카테고리별 급상승 추이 조회")
public class DashboardController {

    private final DashboardTrendsService dashboardTrendsService;

    public DashboardController(DashboardTrendsService dashboardTrendsService) {
        this.dashboardTrendsService = dashboardTrendsService;
    }

    @GetMapping("/trends")
    @Operation(summary = "카테고리별 급상승 추이 조회",
            description = "period=WEEKLY(기본)면 최근 4주를 주 단위로, DAILY면 최근 7일을 일 단위로 "
                    + "RelationType(4종)별 신규 Block 개수를 반환한다.")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<DashboardTrendsResponse> trends(
            @RequestParam(defaultValue = "WEEKLY") TrendPeriod period) {
        return ApiResponse.ok(dashboardTrendsService.getTrends(period));
    }
}
