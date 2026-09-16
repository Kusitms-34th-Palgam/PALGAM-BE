package com.palgam.api.positioning.dto;

import com.palgam.domain.collection.RelationType;
import java.math.BigDecimal;
import java.util.List;

/**
 * 미리보기 한 행.
 *
 * <p>{@code relativeX}/{@code relativeY}가 {@code null}인 것은 0이 아니라 좌표 미산출이며,
 * 이유는 {@code coordinateStatus}가 구분한다. {@code overallScore}는 좌표와 무관한
 * 조사 우선순위이며 버블 크기·정렬 보조값으로만 쓴다.</p>
 */
public record PositioningMapPreviewBlockResponse(
        Long blockId,
        String title,
        List<String> keywords,
        RelationType relationType,
        BigDecimal overallScore,
        BigDecimal relativeX,
        BigDecimal relativeY,
        PositioningCoordinateStatus coordinateStatus,
        int displayOrder
) {
}
