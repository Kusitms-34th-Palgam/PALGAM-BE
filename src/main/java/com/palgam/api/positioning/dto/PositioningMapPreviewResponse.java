package com.palgam.api.positioning.dto;

import java.util.List;

/**
 * 미리보기 응답. 아무것도 저장하지 않는다.
 *
 * <p>{@code formulaVersion}은 좌표를 가진 Block이 하나도 없으면 {@code null}이다.
 * {@code placeableCount}는 저장 가능 여부를 화면이 미리 판단하는 데 쓴다.</p>
 */
public record PositioningMapPreviewResponse(
        List<PositioningMapPreviewBlockResponse> blocks,
        String formulaVersion,
        int placeableCount
) {
}
