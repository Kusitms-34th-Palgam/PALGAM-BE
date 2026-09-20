package com.palgam.api.dashboard;

import com.palgam.api.dashboard.dto.BusinessScope;
import com.palgam.api.dashboard.dto.DashboardHeatmapResponse;
import com.palgam.api.dashboard.dto.DashboardRankingsResponse;
import com.palgam.api.dashboard.dto.DashboardSummaryResponse;
import com.palgam.api.dashboard.dto.DashboardTrendsResponse;
import com.palgam.api.dashboard.dto.TopSignalsResponse;
import com.palgam.api.dashboard.dto.TrendPeriod;
import com.palgam.application.dashboard.DashboardHeatmapService;
import com.palgam.application.dashboard.DashboardRankingsService;
import com.palgam.application.dashboard.DashboardSummaryService;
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
    private final DashboardRankingsService dashboardRankingsService;
    private final DashboardHeatmapService dashboardHeatmapService;
    private final DashboardSummaryService dashboardSummaryService;

    public DashboardController(DashboardTrendsService dashboardTrendsService,
                               DashboardTopSignalsService dashboardTopSignalsService,
                               DashboardRankingsService dashboardRankingsService,
                               DashboardHeatmapService dashboardHeatmapService,
                               DashboardSummaryService dashboardSummaryService) {
        this.dashboardTrendsService = dashboardTrendsService;
        this.dashboardTopSignalsService = dashboardTopSignalsService;
        this.dashboardRankingsService = dashboardRankingsService;
        this.dashboardHeatmapService = dashboardHeatmapService;
        this.dashboardSummaryService = dashboardSummaryService;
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

    @GetMapping("/rankings")
    @Operation(summary = "주요 키워드 순위 조회",
            description = "전체 Block의 keywords 중 가장 많이 등장한 키워드를 개수 내림차순 상위 8개 반환한다. "
                    + "동률이면 가나다순으로 고정한다.")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<DashboardRankingsResponse> rankings() {
        return ApiResponse.ok(dashboardRankingsService.getKeywordRankings());
    }

    @GetMapping("/channel-category-heatmap")
    @Operation(summary = "메가트렌드×채널 히트맵 조회",
            description = "행은 연결된 Block이 가장 많은 MegaTrend 상위 5개, 열은 근거가 가장 많은 "
                    + "Channel 상위 6개다. 전체 기간 누적이며 기간 필터는 없다.")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<DashboardHeatmapResponse> channelCategoryHeatmap() {
        return ApiResponse.ok(dashboardHeatmapService.getHeatmap());
    }

    @GetMapping("/summary")
    @Operation(summary = "홈 대시보드 요약 조회",
            description = "인사말에 쓸 이름, 지난 방문 이후 신규 시드 수, 신규/급상승/고득점 Signal 카운트와 "
                    + "전주 대비 증감, 고득점 Block 기반 AI 주간 동향 요약(주 1회 생성/캐시), "
                    + "overallScore 5단계 분포를 반환한다.")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<DashboardSummaryResponse> summary(@AuthenticationPrincipal Long memberId) {
        return ApiResponse.ok(dashboardSummaryService.getSummary(memberId));
    }
}
