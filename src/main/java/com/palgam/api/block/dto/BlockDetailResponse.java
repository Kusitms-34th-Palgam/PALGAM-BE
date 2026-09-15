package com.palgam.api.block.dto;

import com.palgam.domain.analysis.ScoreStatus;
import com.palgam.domain.collection.RelationType;
import com.palgam.domain.common.BusinessDivision;
import java.math.BigDecimal;
import java.util.List;

/**
 * @param analysis 최신 분석. 분석 이력이 없으면 {@code null}이며 오류가 아니다.
 */
public record BlockDetailResponse(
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
        BlockAnalysisResponse analysis,
        BlockCommentsResponse comments
) {
}
