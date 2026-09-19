package com.palgam.domain.positioning;

import lombok.*;

import jakarta.persistence.*;
import com.palgam.domain.collection.Block;
import java.time.Instant;

/**
 * 한 실행에서 한 회사·한 지표·한 질의 계층으로 관측한 값.
 *
 * <p>{@code value}가 {@code NULL}인 것은 0이 아니라 <b>모름</b>이며 집계 분모에
 * 넣지 않는다. 0건은 {@link ActivityStatus#EMPTY}로만 표현된다.</p>
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "competitive_observation")
public class CompetitiveObservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "run_id", nullable = false)
    private CompetitivePositioningRun run;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "block_id", nullable = false)
    private Block block;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private CompetitiveCompany company;

    @Enumerated(EnumType.STRING)
    @Column(name = "metric", length = 10, nullable = false)
    private PositioningMetric metric;

    @Enumerated(EnumType.STRING)
    @Column(name = "query_tier", length = 10, nullable = false)
    private QueryTier queryTier;

    /** 중복 제거 후 관측값. 비수집 상태면 {@code NULL}이다. */
    @Column(name = "value")
    private Integer value;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 20, nullable = false)
    private ActivityStatus status;

    @Column(name = "window_start")
    private Instant windowStart;

    @Column(name = "window_end")
    private Instant windowEnd;

    /** 실제로 사용한 질의 문자열 전체. 이 값 없이는 좌표가 재현되지 않는다. */
    @Column(name = "query_string", columnDefinition = "text", nullable = false)
    private String queryString;

    /** 수집 시각. 원문 게시 시각과 다르다. */
    @Column(name = "collected_at", nullable = false)
    private Instant collectedAt;

    @Column(name = "dedup_method", length = 50)
    private String dedupMethod;

    /** 중복 제거 전 행 수. {@code value}와 함께 보존한다. */
    @Column(name = "row_count_raw")
    private Integer rowCountRaw;
}
