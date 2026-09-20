package com.palgam.api.dashboard.dto;

import java.util.List;

public record DashboardRankingsResponse(
        List<KeywordRankingItemResponse> items
) {
}
