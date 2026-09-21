package com.palgam.api.block.dto;

/** recentGrowth 대비 forecastCagr의 변화율 구간. UI 해석용이며 시장 점수에는 쓰지 않는다. */
public enum GrowthTrend {
    SHARPLY_ACCELERATING,
    ACCELERATING,
    STEADY,
    DECELERATING,
    SHARPLY_DECELERATING
}
