package com.palgam.domain.analysis;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.palgam.domain.collection.Block;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Python 파이프라인이 계산한 신규 상세 계약의 버전별 결과. Spring은 조회만 한다. */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "block_detail_snapshot")
public class BlockDetailSnapshot {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "block_id", nullable = false)
    private Block block;

    @Column(nullable = false) private Integer version;
    @Column(name = "formula_version", nullable = false) private String formulaVersion;
    @Column(name = "dataset_version", nullable = false) private String datasetVersion;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private DetailSnapshotStatus status;
    @Column(name = "status_reason", columnDefinition = "text") private String statusReason;
    @Column(name = "overall_score", precision = 5, scale = 2) private BigDecimal overallScore;
    @Column(name = "overall_summary", columnDefinition = "text") private String overallSummary;
    @Column(name = "customer_evidence_score", precision = 5, scale = 2) private BigDecimal customerEvidenceScore;
    @Column(name = "market_score", precision = 5, scale = 2) private BigDecimal marketScore;
    @Column(name = "fit_score", precision = 5, scale = 2) private BigDecimal fitScore;
    @Column(name = "competition_gap_score", precision = 5, scale = 2) private BigDecimal competitionGapScore;
    @Column(name = "lg_opportunity_score", precision = 5, scale = 2) private BigDecimal lgOpportunityScore;
    @Column(name = "technology_fit_score", precision = 5, scale = 2) private BigDecimal technologyFitScore;
    @Column(name = "customer_channel_fit_score", precision = 5, scale = 2) private BigDecimal customerChannelFitScore;
    @Column(name = "portfolio_fit_score", precision = 5, scale = 2) private BigDecimal portfolioFitScore;
    @Column(name = "market_name", columnDefinition = "text") private String marketName;
    @Column(name = "market_scope", columnDefinition = "text") private String marketScope;
    @Column(name = "current_size_year") private Integer currentSizeYear;
    @Column(name = "current_size_value") private BigDecimal currentSizeValue;
    @Column(name = "current_size_unit") private String currentSizeUnit;
    @Column(name = "historical_cagr") private BigDecimal historicalCagr;
    @Column(name = "historical_cagr_note", columnDefinition = "text") private String historicalCagrNote;
    @Column(name = "recent_growth") private BigDecimal recentGrowth;
    @Column(name = "recent_growth_period") private String recentGrowthPeriod;
    @Column(name = "forecast_cagr") private BigDecimal forecastCagr;
    @Column(name = "market_source_name", columnDefinition = "text") private String marketSourceName;
    @Column(name = "market_source_url", columnDefinition = "text") private String marketSourceUrl;
    @Column(columnDefinition = "text") private String judgment;
    @Column(columnDefinition = "text") private String business;
    @Column(name = "customer_task", columnDefinition = "text") private String customerTask;
    @Column(name = "product_gap", columnDefinition = "text") private String productGap;
    @Column(name = "competitor_activity", columnDefinition = "text") private String competitorActivity;
    @JdbcTypeCode(SqlTypes.JSON) @Column(columnDefinition = "jsonb", nullable = false) private JsonNode channels = JsonNodeFactory.instance.arrayNode();
    @JdbcTypeCode(SqlTypes.JSON) @Column(name = "related_products", columnDefinition = "jsonb", nullable = false) private JsonNode relatedProducts = JsonNodeFactory.instance.arrayNode();
    @JdbcTypeCode(SqlTypes.JSON) @Column(name = "related_technologies", columnDefinition = "jsonb", nullable = false) private JsonNode relatedTechnologies = JsonNodeFactory.instance.arrayNode();
    @JdbcTypeCode(SqlTypes.JSON) @Column(name = "internal_checks", columnDefinition = "jsonb", nullable = false) private JsonNode internalChecks = JsonNodeFactory.instance.objectNode();
    @Column(name = "analyzed_at", nullable = false) private Instant analyzedAt;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
}
