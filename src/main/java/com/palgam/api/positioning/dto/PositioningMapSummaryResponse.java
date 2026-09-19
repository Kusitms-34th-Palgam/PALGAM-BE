package com.palgam.api.positioning.dto;

import java.time.Instant;

/** 목록 한 행. */
public record PositioningMapSummaryResponse(
        Long id,
        String name,
        long blockCount,
        Instant createdAt,
        Instant updatedAt
) {
}
