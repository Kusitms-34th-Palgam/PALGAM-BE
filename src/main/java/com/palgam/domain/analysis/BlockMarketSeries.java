package com.palgam.domain.analysis;

import jakarta.persistence.*;
import java.math.BigDecimal;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity @Getter @NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "block_market_series")
public class BlockMarketSeries {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "snapshot_id", nullable = false) private BlockDetailSnapshot snapshot;
    @Column(name = "series_year", nullable = false) private Integer seriesYear;
    @Column(nullable = false) private BigDecimal value;
    @Column(nullable = false) private String unit;
    @Column(name = "display_order", nullable = false) private Integer displayOrder;
}
