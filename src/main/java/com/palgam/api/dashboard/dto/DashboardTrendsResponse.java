package com.palgam.api.dashboard.dto;

import java.util.List;

public record DashboardTrendsResponse(
        List<TrendBucketResponse> items
) {
}
