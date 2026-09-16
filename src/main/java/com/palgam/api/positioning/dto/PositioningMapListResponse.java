package com.palgam.api.positioning.dto;

import java.util.List;

/** 저장한 맵 목록. 저장한 맵이 없으면 빈 배열이며 오류가 아니다. */
public record PositioningMapListResponse(List<PositioningMapSummaryResponse> maps) {
}
