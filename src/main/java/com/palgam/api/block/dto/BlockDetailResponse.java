package com.palgam.api.block.dto;

import com.palgam.domain.analysis.BlockDetailStatus;
import com.palgam.domain.common.BusinessDivision;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** 블록 상세의 단일 응답. 카드 펼침/접힘은 프런트가 처리한다. */
public record BlockDetailResponse(
        Long id,
        String name,
        BusinessDivision businessType,
        List<String> keywords,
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
            List<Evidence> evidence
    ) {
    }

    public record Axis(String name, BigDecimal score, String reason, String tone) {
    }

    public record Evidence(String title, LocalDate date, String summary, String url) {
    }

    public record Market(
            BigDecimal score,
            String name,
            String scope,
            CurrentSize currentSize,
            BigDecimal historicalCagr,
            String historicalCagrNote,
            BigDecimal recentGrowth,
            String recentGrowthPeriod,
            BigDecimal forecastCagr,
            List<SeriesPoint> series,
            Source source
    ) {
    }

    public record CurrentSize(Integer year, BigDecimal value, String unit) {
    }

    public record SeriesPoint(Integer year, BigDecimal value, String unit) {
    }

    public record Source(String name, String url) {
    }

    public record LgOpportunity(
            BigDecimal score,
            String judgment,
            BigDecimal technologyFit,
            BigDecimal customerChannelFit,
            BigDecimal portfolioFit,
            String business,
            String customerTask,
            String productGap,
            String competitorActivity,
            List<String> relatedProducts,
            List<String> relatedTechnologies,
            Object internalChecks
    ) {
    }
}
