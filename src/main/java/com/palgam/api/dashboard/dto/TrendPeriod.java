package com.palgam.api.dashboard.dto;

/** 대시보드 추이 조회 단위. {@code docs/specs/dashboard-trends.md} 참고. */
public enum TrendPeriod {
    /** 최근 4주, 월요일 시작 주 단위. */
    WEEKLY,
    /** 최근 7일, 일 단위. */
    DAILY
}
