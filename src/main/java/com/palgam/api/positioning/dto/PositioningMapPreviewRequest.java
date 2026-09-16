package com.palgam.api.positioning.dto;

import java.util.List;

/**
 * 미리보기 요청.
 *
 * <p>개수·중복 규칙은 {@code POSITIONING_MAP_002}로 응답해야 하므로 bean validation이 아니라
 * 서비스에서 검증한다.</p>
 */
public record PositioningMapPreviewRequest(List<Long> blockIds) {
}
