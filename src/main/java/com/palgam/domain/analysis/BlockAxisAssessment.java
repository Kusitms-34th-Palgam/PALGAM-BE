package com.palgam.domain.analysis;

import lombok.*;

import jakarta.persistence.*;
import com.palgam.domain.analysis.BlockAnalysis;

/** Block 분석의 개별 축 평가. */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "block_axis_assessment")
public class BlockAxisAssessment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "block_analysis_id", nullable = false)
    private BlockAnalysis blockAnalysis;

    @Enumerated(EnumType.STRING)
    @Column(name = "axis", length = 20, nullable = false)
    private AxisType axis;

    @Column(name = "score")
    private Short score;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 20, nullable = false)
    private AssessmentStatus status;

    @Column(name = "rationale", columnDefinition = "text")
    private String rationale;

    public BlockAxisAssessment(
            BlockAnalysis blockAnalysis,
            AxisType axis,
            Short score,
            AssessmentStatus status,
            String rationale
    ) {
        this.blockAnalysis = blockAnalysis;
        this.axis = axis;
        this.score = score;
        this.status = status;
        this.rationale = rationale;
    }
}
