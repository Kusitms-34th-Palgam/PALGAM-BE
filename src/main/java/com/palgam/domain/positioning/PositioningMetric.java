package com.palgam.domain.positioning;

/** 좌표 입력이 되는 세 지표. */
public enum PositioningMetric {

    /** 최근 3년 출원인 귀속 공보 수. */
    PATENT,
    /** 공식 라인업 존재 여부(0/1). */
    PRODUCT,
    /** 최근 1년 중복 제거 기사 수. */
    NEWS
}
