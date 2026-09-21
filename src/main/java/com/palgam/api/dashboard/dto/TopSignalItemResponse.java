package com.palgam.api.dashboard.dto;

import com.palgam.domain.common.BusinessDivision;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

public record TopSignalItemResponse(
        int rank,
        Long id,
        String title,
        BusinessDivision businessDivision,
        BigDecimal overallScore,
        @Schema(description = "7일 전 시점 기준 최신 점수 대비 증감. 그 시점에 분석 이력이 없으면 null")
        BigDecimal scoreChange
) {
}
