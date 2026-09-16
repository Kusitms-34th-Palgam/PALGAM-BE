package com.palgam.domain.positioning;

import lombok.*;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * 관측을 뒷받침하는 출처.
 *
 * <p>제품 관측 {@code 1}은 {@link ObservationEvidenceType#OFFICIAL_PRODUCT} 근거 URL
 * 없이 저장할 수 없다. 이 규칙은 행 사이의 관계라 DB CHECK로 표현되지 않으며,
 * 적재 트랜잭션의 검증문과 조회 테스트가 함께 강제한다.</p>
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "competitive_observation_evidence")
public class CompetitiveObservationEvidence {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "observation_id", nullable = false)
    private CompetitiveObservation observation;

    @Enumerated(EnumType.STRING)
    @Column(name = "evidence_type", length = 20, nullable = false)
    private ObservationEvidenceType evidenceType;

    @Column(name = "url", columnDefinition = "text", nullable = false)
    private String url;

    /** 근거를 확보한 시각. */
    @Column(name = "captured_at", nullable = false)
    private Instant capturedAt;

    /** 판단 근거 요약. 원문 전문을 넣지 않는다. */
    @Column(name = "note", columnDefinition = "text")
    private String note;
}
