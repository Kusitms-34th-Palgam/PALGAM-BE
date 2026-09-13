package com.palgam.domain.analysis;

import lombok.*;

import jakarta.persistence.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.palgam.domain.collection.Block;
import java.math.BigDecimal;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Python 분석 파이프라인이 확정한 Block 분석 버전. */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "block_analysis")
public class BlockAnalysis {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "block_id", nullable = false)
    private Block block;

    @Column(name = "version", nullable = false)
    private Integer version;

    @Column(name = "overall_score", precision = 5, scale = 2)
    private BigDecimal overallScore;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "lg_connection", columnDefinition = "jsonb")
    private JsonNode lgConnection;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "why_trending", columnDefinition = "jsonb", nullable = false)
    private JsonNode whyTrending = JsonNodeFactory.instance.arrayNode();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "competitor_startup", columnDefinition = "jsonb", nullable = false)
    private JsonNode competitorStartup = JsonNodeFactory.instance.arrayNode();

    @Column(name = "analyzed_at", nullable = false)
    private Instant analyzedAt;

    public BlockAnalysis(
            Block block,
            int version,
            BigDecimal overallScore,
            JsonNode lgConnection,
            JsonNode whyTrending,
            JsonNode competitorStartup,
            Instant analyzedAt
    ) {
        this.block = block;
        this.version = version;
        this.overallScore = overallScore;
        this.lgConnection = lgConnection;
        this.whyTrending = whyTrending == null ? JsonNodeFactory.instance.arrayNode() : whyTrending;
        this.competitorStartup = competitorStartup == null
                ? JsonNodeFactory.instance.arrayNode()
                : competitorStartup;
        this.analyzedAt = analyzedAt;
    }
}
