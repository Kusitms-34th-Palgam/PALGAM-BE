package com.palgam.api.positioning.dto;

import com.palgam.domain.common.BusinessDivision;
import io.swagger.v3.oas.annotations.media.Schema;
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
        BusinessDivision businessDivision,
        BigDecimal overallScore,
        @Schema(
                description = "기존 3C market_activity_x를 100으로 나눈 X 좌표. 미산출이면 null.",
                example = "0.846800",
                nullable = true)
        BigDecimal relativeX,
        @Schema(
                description = "기존 3C lg_deficit_y를 100으로 나눈 Y 좌표. 미산출이면 null.",
                example = "0.394500",
                nullable = true)
        BigDecimal relativeY,
        PositioningCoordinateStatus coordinateStatus,
        int displayOrder
) {
}
