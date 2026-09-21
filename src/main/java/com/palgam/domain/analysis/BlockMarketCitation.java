package com.palgam.domain.analysis;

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
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 시장 조사 항목별 원문 출처와 인용. Python이 원형을 저장하고 Spring은 조회만 한다. */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "block_market_citation")
public class BlockMarketCitation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "snapshot_id", nullable = false)
    private BlockDetailSnapshot snapshot;

    @Column(name = "display_order", nullable = false)
    private Integer displayOrder;

    @Enumerated(EnumType.STRING)
    @Column(name = "cited_for", length = 30, nullable = false)
    private MarketCitationMetric citedFor;

    @Column(name = "source_name", length = 500, nullable = false)
    private String sourceName;

    @Column(name = "source_url", columnDefinition = "text", nullable = false)
    private String sourceUrl;

    @Column(name = "citation", columnDefinition = "text", nullable = false)
    private String citation;

    @Column(name = "captured_at")
    private Instant capturedAt;
}
