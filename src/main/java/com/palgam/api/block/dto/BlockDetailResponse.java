package com.palgam.api.block.dto;

import com.palgam.domain.analysis.DetailSnapshotStatus;
import com.palgam.domain.common.BusinessDivision;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** 단일 호출로 블록 상세 카드 전체를 제공하는 새 상세 계약. */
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
    public record Overall(BigDecimal score, DetailSnapshotStatus status, String summary) { }
    public record CustomerEvidence(BigDecimal score, List<Axis> axes, List<String> channels, List<Evidence> evidence) { }
    public record Axis(String name, BigDecimal score, String reason, String tone) { }
    public record Evidence(String title, LocalDate date, String summary, String url) { }
    public record Market(BigDecimal score, String name, String scope, CurrentSize currentSize,
                         BigDecimal historicalCagr, String historicalCagrNote, BigDecimal recentGrowth,
                         String recentGrowthPeriod, BigDecimal forecastCagr, List<Series> series, Source source) { }
    public record CurrentSize(Integer year, BigDecimal value, String unit) { }
    public record Series(Integer year, BigDecimal value, String unit) { }
    public record Source(String name, String url) { }
    public record LgOpportunity(BigDecimal score, String judgment, BigDecimal technologyFit,
                                BigDecimal customerChannelFit, BigDecimal portfolioFit, String business,
                                String customerTask, String productGap, String competitorActivity,
                                List<String> relatedProducts, List<String> relatedTechnologies,
                                Object internalChecks) { }
}
