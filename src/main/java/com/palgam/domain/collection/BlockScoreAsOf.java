package com.palgam.domain.collection;

import java.math.BigDecimal;

/** 특정 시점 기준 그때까지의 최신 overallScore. 주목할 시드의 7일 전 대비 증감 계산용. */
public record BlockScoreAsOf(Long blockId, BigDecimal overallScore) {
}
