package com.palgam.api.block.dto;

/** BE가 성장률 변화를 계산할 수 없는 직접 원인. */
public enum GrowthRateChangeUnavailableReason {
    RECENT_GROWTH_MISSING,
    FORECAST_CAGR_MISSING,
    RECENT_AND_FORECAST_GROWTH_MISSING
}
