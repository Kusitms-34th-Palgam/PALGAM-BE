package com.palgam.domain.collection;

/** 카테고리×채널 히트맵 셀. 해당 MegaTrend에 연결 + 해당 Channel 근거가 있는 distinct Block 수. */
public record HeatmapCellRow(Long megaTrendId, Long channelId, long count) {
}
