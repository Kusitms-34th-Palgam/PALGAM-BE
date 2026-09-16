package com.palgam.domain.positioning;

import lombok.*;

import jakarta.persistence.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import java.math.BigDecimal;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Python 파이프라인이 확정한 3C 좌표 산출 실행.
 *
 * <p>산식 버전·비교군 버전·정규화 상한은 실행 단위로 하나다. 상한은 배치마다
 * 바뀌므로 이 값을 남기지 않으면 과거 좌표를 재현할 수 없다. 서로 다른
 * {@code formulaVersion}의 좌표는 같은 지도에서 비교하지 않는다.</p>
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "competitive_positioning_run")
public class CompetitivePositioningRun {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 실행을 식별하는 안정 키. 재적재 시 같은 실행임을 판별한다. */
    @Column(name = "run_key", length = 100, nullable = false)
    private String runKey;

    /** 산식 버전. 질의·비교군·정규화 상한·귀속 기준을 모두 포함한다. */
    @Column(name = "formula_version", length = 100, nullable = false)
    private String formulaVersion;

    @Column(name = "competitor_set_version", length = 100, nullable = false)
    private String competitorSetVersion;

    @Column(name = "query_version", length = 100, nullable = false)
    private String queryVersion;

    @Enumerated(EnumType.STRING)
    @Column(name = "news_attribution", length = 10, nullable = false)
    private NewsAttribution newsAttribution;

    /**
     * 이 실행이 실제로 측정한 지표 집합.
     *
     * <p>{@link PositioningMetric} 코드의 배열이다. 여기에 없는 지표는 0건이 아니라
     * 측정하지 않은 지표이며, 두 축 모두에서 제외되고 남은 가중치가 재정규화된다.</p>
     */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "basis", columnDefinition = "jsonb", nullable = false)
    private JsonNode basis = JsonNodeFactory.instance.arrayNode();

    /** 실제로 계산에 들어간 지표 가중치의 합. {@code 1.00} 미만이면 부분 basis다. */
    @Column(name = "basis_weight", precision = 3, scale = 2, nullable = false)
    private BigDecimal basisWeight;

    /** 특허 정규화 상한. 측정하지 않은 실행에서는 {@code NULL}이다. */
    @Column(name = "scale_patent", precision = 12, scale = 4)
    private BigDecimal scalePatent;

    /** 뉴스 정규화 상한. 측정하지 않은 실행에서는 {@code NULL}이다. */
    @Column(name = "scale_news", precision = 12, scale = 4)
    private BigDecimal scaleNews;

    /** 이 값 미만의 시장 활동성은 {@link CoordinateStatus#LOW_ACTIVITY}로 판정한다. */
    @Column(name = "minimum_market_activity", precision = 5, scale = 2, nullable = false)
    private BigDecimal minimumMarketActivity;

    /** 좌표 산출 시각. 관측 수집 시각과 다르다. */
    @Column(name = "generated_at", nullable = false)
    private Instant generatedAt;

    /** 공유 DB에 적재된 시각. */
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
