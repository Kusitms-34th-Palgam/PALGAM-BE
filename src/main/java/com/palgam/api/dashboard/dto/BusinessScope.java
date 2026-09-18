package com.palgam.api.dashboard.dto;

/** 주목할 시드 순위 조회 기준. {@code docs/specs/dashboard-top-signals.md} 참고. */
public enum BusinessScope {
    /** 요청한 사용자 본인의 소속 사업부만. */
    MY_DIVISION,
    /** 전체 사업부. */
    ALL
}
