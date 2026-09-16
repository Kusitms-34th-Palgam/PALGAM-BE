package com.palgam.api.positioning.dto;

import com.palgam.domain.collection.RelationType;
import java.math.BigDecimal;
import java.util.List;

/**
 * 저장 맵 상세의 한 행.
 *
 * <p>표시 정보와 좌표의 기준 시점이 다르다. 제목·키워드·연관성·점수는 <b>현재</b> Block 값이고
 * 좌표만 <b>저장 당시</b> 스냅샷이다. 저장된 Block은 정의상 좌표를 가지므로
 * {@code coordinateStatus}를 두지 않는다.</p>
 */
public record PositioningMapSavedBlockResponse(
        Long blockId,
        String title,
        List<String> keywords,
        RelationType relationType,
        BigDecimal overallScore,
        BigDecimal relativeX,
        BigDecimal relativeY,
        int displayOrder
) {
}
