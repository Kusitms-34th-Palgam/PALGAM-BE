package com.palgam.api.dashboard.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record DashboardSummaryResponse(
        String userName,
        long newSeedCountSinceLastVisit,
        SignalCountResponse newSignalCount,
        SignalCountResponse risingSignalCount,
        SignalCountResponse highScoreSignalCount,
        @Schema(description = "생성 실패 또는 고득점 시드 없음이면 null") String weeklyTrendSummary,
        List<ScoreDistributionItemResponse> scoreDistribution
) {
}
