package com.palgam.api.positioning.dto;

import java.time.Instant;

/** 저장 결과. */
public record PositioningMapCreateResponse(
        Long id,
        String name,
        int blockCount,
        Instant createdAt,
        Instant updatedAt
) {
}
