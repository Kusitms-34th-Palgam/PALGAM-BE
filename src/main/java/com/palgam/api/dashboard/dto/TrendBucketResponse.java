package com.palgam.api.dashboard.dto;

import java.util.List;

public record TrendBucketResponse(
        String period,
        List<CategoryCountResponse> categories
) {
}
