package com.palgam.api.dashboard;

import com.palgam.api.dashboard.dto.BusinessScope;
import com.palgam.api.dashboard.dto.DashboardTrendsResponse;
import com.palgam.api.dashboard.dto.TopSignalsResponse;
import com.palgam.api.dashboard.dto.TrendPeriod;
import com.palgam.application.dashboard.DashboardTopSignalsService;
import com.palgam.application.dashboard.DashboardTrendsService;
import com.palgam.global.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dashboard")
@Tag(name = "Dashboard", description = "대시보드 위젯 조회")
public class DashboardController {

    private final DashboardTrendsService dashboardTrendsService;
    private final DashboardTopSignalsService dashboardTopSignalsService;

    public DashboardController(DashboardTrendsService dashboardTrendsService,
                               DashboardTopSignalsService dashboardTopSignalsService) {
        this.dashboardTrendsService = dashboardTrendsService;
        this.dashboardTopSignalsService = dashboardTopSignalsService;
    }

    @GetMapping("/trends")
    @Operation(summary = "카테고리별 급상승 추이 조회",
            description = "period=WEEKLY(기본)면 최근 4주를 주 단위로, DAILY면 최근 7일을 일 단위로 "
                    + "BusinessDivision(4종)별 신규 Block 개수를 반환한다.")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<DashboardTrendsResponse> trends(
            @RequestParam(defaultValue = "WEEKLY") TrendPeriod period) {
        return ApiResponse.ok(dashboardTrendsService.getTrends(period));
    }

    @GetMapping("/top-signals")
    @Operation(summary = "주목할 시드 순위 조회",
            description = "businessScope=MY_DIVISION(기본)이면 내 사업부, ALL이면 전체 사업부 기준으로 "
                    + "최신 overallScore 상위 4개를 순위와 7일 전 대비 증감(scoreChange)과 함께 반환한다.")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<TopSignalsResponse> topSignals(
            @AuthenticationPrincipal Long memberId,
            @RequestParam(defaultValue = "MY_DIVISION") BusinessScope businessScope) {
        return ApiResponse.ok(dashboardTopSignalsService.getTopSignals(memberId, businessScope));
    }
}
