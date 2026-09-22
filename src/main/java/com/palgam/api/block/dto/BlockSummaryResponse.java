package com.palgam.api.block.dto;

import com.palgam.domain.analysis.ScoreStatus;
import com.palgam.domain.common.BusinessDivision;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * 목록 한 행.
 *
 * <p>점수는 상세와 같은 행에서 읽는다 — Block별 최대 {@code version}의
 * {@code block_detail_snapshot} 원시값이다. Spring은 점수를 재산출하거나 다른 분석
 * 테이블 값과 섞지 않는다.
 *
 * <p>{@code overallScore}가 {@code null}이면 미산출이고 {@code 0.00}은 측정된 값이다.
 * 상세 스냅샷은 {@code READY}에서만 {@code overallScore}를 가지므로(DB CHECK)
 * {@code coverage}는 점수가 실릴 때 {@code 1.00}, 그 외에는 {@code null}이다.
 * {@code PARTIAL} 점수를 새로 만들지 않는다.
 */
public record BlockSummaryResponse(
        Long id,
        String title,
        String summary,
        BusinessDivision businessDivision,
        List<MegaTrendResponse> megaTrends,
        List<String> keywords,
        BigDecimal overallScore,
        BigDecimal coverage,
        ScoreStatus scoreStatus,
        boolean bookmarked,
        long commentCount,
        Instant analyzedAt
) {
}
