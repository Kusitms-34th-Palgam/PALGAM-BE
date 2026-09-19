package com.palgam.api.user.dto;

import com.palgam.domain.collection.RelationType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record RecentSignalResponse(
        Long blockId,
        String title,
        RelationType relationType,
        @Schema(description = "미산출이면 null") BigDecimal overallScore,
        List<String> keywords,
        boolean isBookmarked,
        Instant viewedAt
) {
}
