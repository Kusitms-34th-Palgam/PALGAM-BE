package com.palgam.domain.analysis;

import java.math.BigDecimal;

/**
 * 조회 화면이 점수를 어떻게 읽어야 하는지 구분하는 상태.
 *
 * <p>{@code overallScore}는 5축 전체가 아니라 측정된 축만으로 계산한 부분 점수일 수 있다.
 * 부분 점수를 완결된 사업성 점수처럼 비교하면 근거 확보량 차이를 사업성 차이로 읽게 되므로
 * {@code coverage}로 둘을 구분한다.
 *
 * <p>{@code overallScore}가 {@code 0.00}인 것은 "제조사 주장만 확인됨"이라는 <b>측정된 값</b>이다.
 * {@code null}만 미산출이며, 둘을 falsy 검사로 묶으면 측정된 0점이 미분석으로 표시된다.
 */
public enum ScoreStatus {

    /** 최신 분석이 없거나 점수를 산출하지 못했다. */
    PENDING,

    /** 점수가 있으나 일부 축만 측정했다. */
    PARTIAL,

    /** 점수가 있고 5축이 모두 측정됐다. */
    SCORED;

    public static ScoreStatus of(BigDecimal overallScore, BigDecimal coverage) {
        if (overallScore == null) {
            return PENDING;
        }
        if (coverage != null && coverage.compareTo(BigDecimal.ONE) >= 0) {
            return SCORED;
        }
        return PARTIAL;
    }
}
