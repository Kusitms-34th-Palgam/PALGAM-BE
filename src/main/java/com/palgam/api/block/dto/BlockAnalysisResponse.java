package com.palgam.api.block.dto;

import com.fasterxml.jackson.databind.JsonNode;
import com.palgam.domain.analysis.ScoreStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * 최신 분석.
 *
 * <p>{@code lgConnection}·{@code whyTrending}·{@code competitorStartup}은 파이프라인이 저장한
 * JSONB 원형을 그대로 전달한다. 중간에서 재구성하면 합의된 구조와 어긋난 값이 조용히 사라진다.
 *
 * <p>{@code lgConnection}은 아직 판단하지 않았으면 {@code null}이다. 빈 객체는 "판단했으나
 * 내용 없음"이라 의미가 다르므로 쓰지 않는다.
 */
public record BlockAnalysisResponse(
        Long id,
        Integer version,
        Instant analyzedAt,
        BigDecimal overallScore,
        BigDecimal coverage,
        ScoreStatus scoreStatus,
        JsonNode lgConnection,
        List<AxisAssessmentResponse> axes,
        JsonNode whyTrending,
        JsonNode competitorStartup
) {
}
