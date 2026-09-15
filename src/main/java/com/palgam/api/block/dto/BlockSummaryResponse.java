package com.palgam.api.block.dto;

import com.palgam.domain.analysis.ScoreStatus;
import com.palgam.domain.collection.RelationType;
import com.palgam.domain.common.BusinessDivision;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * 목록 한 행.
 *
 * <p>{@code overallScore}가 {@code null}이면 미산출이고 {@code 0.00}은 측정된 값이다.
 * {@code coverage}가 {@code 1.00} 미만이면 일부 축만 반영된 부분 점수다.
 */
public record BlockSummaryResponse(
        Long id,
        String title,
        String summary,
        BusinessDivision businessDivision,
        List<MegaTrendResponse> megaTrends,
        RelationType relationType,
        List<String> keywords,
        BigDecimal overallScore,
        BigDecimal coverage,
        ScoreStatus scoreStatus,
        boolean bookmarked,
        long commentCount,
        Instant analyzedAt
) {
}
