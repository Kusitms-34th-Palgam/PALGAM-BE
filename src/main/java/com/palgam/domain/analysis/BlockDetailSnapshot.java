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

/** PALGAM-AI가 확정한 블록 상세 프로토타입의 버전별 산출물. */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "block_detail_snapshot")
public class BlockDetailSnapshot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "block_id", nullable = false)
    private Block block;

    @Column(nullable = false)
    private Integer version;

    @Column(name = "formula_version", length = 100, nullable = false)
    private String formulaVersion;

    @Column(name = "dataset_version", length = 100, nullable = false)
    private String datasetVersion;

    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    private BlockDetailStatus status;

    @Column(name = "status_reason", columnDefinition = "text")
    private String statusReason;

    @Column(name = "overall_score", precision = 5, scale = 2)
    private BigDecimal overallScore;

    @Column(name = "overall_summary", columnDefinition = "text")
    private String overallSummary;

    @Column(name = "customer_evidence_score", precision = 5, scale = 2)
    private BigDecimal customerEvidenceScore;

    @Column(name = "market_score", precision = 5, scale = 2)
    private BigDecimal marketScore;

    @Column(name = "market_size_relative_score", precision = 9, scale = 6)
    private BigDecimal marketSizeRelativeScore;

    @Column(name = "recent_growth_relative_score", precision = 9, scale = 6)
    private BigDecimal recentGrowthRelativeScore;

    @Column(name = "forecast_growth_relative_score", precision = 9, scale = 6)
    private BigDecimal forecastGrowthRelativeScore;

    @Column(name = "fit_score", precision = 9, scale = 6)
    private BigDecimal fitScore;

    @Column(name = "competition_gap_score", precision = 9, scale = 6)
    private BigDecimal competitionGapScore;

    @Column(name = "lg_opportunity_score", precision = 5, scale = 2)
    private BigDecimal lgOpportunityScore;

    @Column(name = "technology_fit_score", precision = 5, scale = 2)
    private BigDecimal technologyFitScore;

    @Column(name = "customer_channel_fit_score", precision = 5, scale = 2)
    private BigDecimal customerChannelFitScore;

    @Column(name = "portfolio_fit_score", precision = 5, scale = 2)
    private BigDecimal portfolioFitScore;

    @Column(name = "market_name", length = 200)
    private String marketName;

    @Column(name = "market_scope", columnDefinition = "text")
    private String marketScope;

    @Column(name = "current_size_year")
    private Integer currentSizeYear;

    @Column(name = "current_size_value", precision = 20, scale = 4)
    private BigDecimal currentSizeValue;

    @Column(name = "current_size_unit", length = 50)
    private String currentSizeUnit;

    @Column(name = "historical_cagr", precision = 9, scale = 4)
    private BigDecimal historicalCagr;

    @Column(name = "historical_cagr_note", columnDefinition = "text")
    private String historicalCagrNote;

    @Column(name = "recent_growth", precision = 9, scale = 4)
    private BigDecimal recentGrowth;

    @Column(name = "recent_growth_period", length = 100)
    private String recentGrowthPeriod;

    @Column(name = "forecast_cagr", precision = 9, scale = 4)
    private BigDecimal forecastCagr;

    @Column(name = "market_source_name", length = 500)
    private String marketSourceName;

    @Column(name = "market_source_url", columnDefinition = "text")
    private String marketSourceUrl;

    @Column(columnDefinition = "text")
    private String judgment;

    @Column(columnDefinition = "text")
    private String business;

    @Column(name = "customer_task", columnDefinition = "text")
    private String customerTask;

    @Column(name = "product_gap", columnDefinition = "text")
    private String productGap;

    @Column(name = "competitor_activity", columnDefinition = "text")
    private String competitorActivity;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", nullable = false)
    private JsonNode channels = JsonNodeFactory.instance.arrayNode();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "related_products", columnDefinition = "jsonb", nullable = false)
    private JsonNode relatedProducts = JsonNodeFactory.instance.arrayNode();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "related_technologies", columnDefinition = "jsonb", nullable = false)
    private JsonNode relatedTechnologies = JsonNodeFactory.instance.arrayNode();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "internal_checks", columnDefinition = "jsonb", nullable = false)
    private JsonNode internalChecks = JsonNodeFactory.instance.objectNode();

    @Column(name = "analyzed_at", nullable = false)
    private Instant analyzedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
