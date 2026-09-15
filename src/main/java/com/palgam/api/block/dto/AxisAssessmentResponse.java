package com.palgam.api.block.dto;

import com.palgam.domain.analysis.AssessmentStatus;
import com.palgam.domain.analysis.AxisType;
import com.palgam.domain.analysis.BlockAxisAssessment;

/**
 * @param score 1~4. 근거가 부족하면 {@code null}이며, 그 이유는 {@code status}가 구분한다.
 */
public record AxisAssessmentResponse(
        AxisType axis,
        Short score,
        AssessmentStatus status,
        String rationale
) {

    public static AxisAssessmentResponse from(BlockAxisAssessment assessment) {
        return new AxisAssessmentResponse(
                assessment.getAxis(),
                assessment.getScore(),
                assessment.getStatus(),
                assessment.getRationale());
    }
}
