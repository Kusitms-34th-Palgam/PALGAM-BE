package com.palgam.api.block.dto;

import com.palgam.domain.analysis.BlockDetailStatus;
import com.palgam.domain.analysis.CustomerEvidenceSourceType;
import com.palgam.domain.analysis.MarketCitationMetric;
import com.palgam.domain.analysis.MarketResearchStatus;
import com.palgam.domain.analysis.MarketScopeType;
import com.palgam.domain.common.BusinessDivision;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** 블록 상세의 단일 응답. 카드 펼침/접힘은 프런트가 처리한다. */
public record BlockDetailResponse(
        Long id,
        String name,
        @Schema(
                description = "기존 Block의 사업부 코드. 표시명이나 축약 코드로 변환하지 않는다.",
                example = "LIVING_SOLUTION")
        BusinessDivision businessType,
        List<String> keywords,
        @Schema(description = "로그인 사용자의 북마크 여부. 목록 응답의 bookmarked와 같은 계약이다.")
        boolean bookmarked,
        Overall overall,
        CustomerEvidence customerEvidence,
        Market market,
        LgOpportunity lgOpportunity
) {
    public record Overall(BigDecimal score, BlockDetailStatus status, String summary) {
    }

    public record CustomerEvidence(
            BigDecimal score,
            List<Axis> axes,
            List<String> channels,
            List<SourceCount> sourceCounts,
            long totalEvidenceCount,
            List<Evidence> evidence
    ) {
    }

    public record Axis(String name, BigDecimal score, String reason, String tone) {
    }

    public record SourceCount(
            CustomerEvidenceDisplayGroup displayGroup,
            String label,
            long count,
            List<SourceTypeCount> sourceTypes
    ) {
    }

    public record SourceTypeCount(CustomerEvidenceSourceType sourceType, long count) {
    }

    public record Evidence(
            String title,
            LocalDate date,
            String summary,
            String url,
            CustomerEvidenceSourceType sourceType,
            CustomerEvidenceDisplayGroup displayGroup
    ) {
    }

    public record Market(
            BigDecimal score,
            String name,
            String scope,
            String taxonomy,
            String mappingLevel,
            String mappingRationale,
            MarketScopeType scopeType,
            String scopeLabel,
            MarketResearchStatus researchStatus,
            String researchStatusReason,
            String geography,
            String currency,
            Integer baseYear,
            String contextMissingReason,
            Size previousSize,
            String previousSizeMissingReason,
            CurrentSize currentSize,
            String currentSizeMissingReason,
            BigDecimal historicalCagr,
            String historicalCagrNote,
            Short historicalCagrPeriodYears,
            BigDecimal recentGrowth,
            String recentGrowthPeriod,
            String recentGrowthMissingReason,
            BigDecimal forecastCagr,
            String forecastCagrMissingReason,
            BigDecimal growthRateChangePp,
            GrowthTrend growthTrend,
            String growthTrendLabel,
            GrowthRateChangeUnavailableReason growthRateChangeUnavailableReason,
            List<SeriesPoint> series,
            Source source,
            List<Citation> citations
    ) {
    }

    public record Size(Integer year, BigDecimal value, String unit) {
    }

    public record CurrentSize(Integer year, BigDecimal value, String unit) {
    }

    public record SeriesPoint(Integer year, BigDecimal value, String unit) {
    }

    public record Source(String name, String url) {
    }

    public record Citation(
            MarketCitationMetric citedFor,
            String sourceName,
            String sourceUrl,
            String citation,
            Instant capturedAt
    ) {
    }

    public record LgOpportunity(
            BigDecimal score,
            String gapStatus,
            String judgment,
            BigDecimal technologyFit,
            BigDecimal customerChannelFit,
            BigDecimal portfolioFit,
            String business,
            String customerTask,
            String productGap,
            String competitorActivity,
            List<RelatedItem> relatedProducts,
            List<RelatedItem> relatedTechnologies,
            List<InternalCheck> internalChecks
    ) {
    }

    public record RelatedItem(String name, String status, String url) {
    }

    public record InternalCheck(String type, String status, String note) {
    }
}
