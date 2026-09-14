package com.palgam.domain.user;

import lombok.*;

import jakarta.persistence.*;
import com.palgam.domain.collection.Block;
import java.math.BigDecimal;

/** 포지셔닝 맵 안에서 Block의 상대 좌표와 순서. */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "positioning_map_block")
public class PositioningMapBlock {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "positioning_map_id", nullable = false)
    private PositioningMap positioningMap;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "block_id", nullable = false)
    private Block block;

    @Column(name = "relative_x", precision = 7, scale = 6, nullable = false)
    private BigDecimal relativeX;

    @Column(name = "relative_y", precision = 7, scale = 6, nullable = false)
    private BigDecimal relativeY;

    @Column(name = "display_order", nullable = false)
    private Integer displayOrder = 0;

    public PositioningMapBlock(
            PositioningMap positioningMap,
            Block block,
            BigDecimal relativeX,
            BigDecimal relativeY,
            int displayOrder
    ) {
        this.positioningMap = positioningMap;
        this.block = block;
        this.relativeX = relativeX;
        this.relativeY = relativeY;
        this.displayOrder = displayOrder;
    }

    public void updatePosition(BigDecimal relativeX, BigDecimal relativeY, int displayOrder) {
        this.relativeX = relativeX;
        this.relativeY = relativeY;
        this.displayOrder = displayOrder;
    }
}
