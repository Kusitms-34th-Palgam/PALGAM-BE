package com.palgam.api.positioning.dto;

import java.time.Instant;

/** 이름 수정 결과. */
public record PositioningMapRenameResponse(
        Long id,
        String name,
        Instant updatedAt
) {
}
