package com.palgam.api.positioning.dto;

import java.time.Instant;
import java.util.List;

/** 저장 맵 상세. 좌표는 저장 당시 값이며 재계산하지 않는다. */
public record PositioningMapDetailResponse(
        Long id,
        String name,
        List<PositioningMapSavedBlockResponse> blocks,
        String formulaVersion,
        Instant createdAt,
        Instant updatedAt
) {
}
