package com.palgam.domain.positioning;

import lombok.*;

import jakarta.persistence.*;
import com.palgam.domain.collection.Block;
import java.math.BigDecimal;

/**
 * 한 실행이 한 Block에 대해 확정한 3C 좌표.
 *
 * <p>X는 경쟁사 시장 활동성, Y는 LG 상대 결핍이며 둘은 서로 다른 것을 측정한다.
 * 두 값을 곱한 단일 순위 점수를 만들지 않고, {@code overallScore}나 5축 점수에
 * 합산하지도 않는다.</p>
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "competitive_positioning_coordinate")
public class CompetitivePositioningCoordinate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "run_id", nullable = false)
    private CompetitivePositioningRun run;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "block_id", nullable = false)
    private Block block;

    @Column(name = "patent_activity", precision = 5, scale = 2)
    private BigDecimal patentActivity;

    @Column(name = "product_activity", precision = 5, scale = 2)
    private BigDecimal productActivity;

    @Column(name = "news_activity", precision = 5, scale = 2)
    private BigDecimal newsActivity;

    @Column(name = "patent_gap", precision = 5, scale = 4)
    private BigDecimal patentGap;

    @Column(name = "product_gap", precision = 5, scale = 4)
    private BigDecimal productGap;

    @Column(name = "news_gap", precision = 5, scale = 4)
    private BigDecimal newsGap;

    /** X축 0~100. 계산 불가면 {@code NULL}이다. */
    @Column(name = "market_activity_x", precision = 5, scale = 2)
    private BigDecimal marketActivityX;

    /** Y축 0~100. 계산 불가이거나 표시하지 않는 판정이면 {@code NULL}이다. */
    @Column(name = "lg_deficit_y", precision = 5, scale = 2)
    private BigDecimal lgDeficitY;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 20, nullable = false)
    private CoordinateStatus status;

    /** {@link CoordinateStatus#READY}가 아닐 때의 사유. */
    @Column(name = "reason", columnDefinition = "text")
    private String reason;

    /** 사업 영역 판정 근거. */
    @Column(name = "scope_rationale", columnDefinition = "text")
    private String scopeRationale;
}
