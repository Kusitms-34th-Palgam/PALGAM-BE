package com.palgam.domain.collection;

/** 카테고리×채널 히트맵의 행(MegaTrend) 총계. 연결된 distinct Block 수 기준. */
public record MegaTrendRowTotal(Long megaTrendId, String megaTrendName, long rowTotal) {
}
