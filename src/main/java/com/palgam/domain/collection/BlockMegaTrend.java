package com.palgam.domain.collection;

import lombok.*;

import jakarta.persistence.*;
import com.palgam.domain.trend.MegaTrend;

/** Python 분류 결과로 생성된 Block-MegaTrend 연결. */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "block_mega_trend")
public class BlockMegaTrend {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "block_id", nullable = false)
    private Block block;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "mega_trend_id", nullable = false)
    private MegaTrend megaTrend;

    @Column(name = "display_order", nullable = false)
    private Short displayOrder = 1;

    public BlockMegaTrend(Block block, MegaTrend megaTrend, short displayOrder) {
        this.block = block;
        this.megaTrend = megaTrend;
        this.displayOrder = displayOrder;
    }
}
