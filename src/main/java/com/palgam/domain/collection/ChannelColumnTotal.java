package com.palgam.domain.collection;

/** 카테고리×채널 히트맵의 열(Channel) 총계. 근거가 있는 distinct Block 수 기준. */
public record ChannelColumnTotal(Long channelId, String channelName, long columnTotal) {
}
