package com.palgam.api.dashboard.dto;

public record KeywordRankingItemResponse(
        int rank,
        String name,
        long count
) {
}
