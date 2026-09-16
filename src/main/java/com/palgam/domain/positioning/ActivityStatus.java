package com.palgam.domain.positioning;

/**
 * 지표별 원시 관측의 수집 상태.
 *
 * <p>어휘의 정본은 PALGAM-AI {@code docs/specs/competitive-positioning.md}다.
 * {@code EMPTY}만 0으로 계산하고, 나머지 비수집 상태는 0건이 아니라 <b>모름</b>이다.
 * 하나라도 있으면 그 Block의 좌표는 만들어지지 않는다.</p>
 */
public enum ActivityStatus {

    /**
     * 수집 성공.
     *
     * <p>값이 {@code 0}일 수 있다. 원문은 잡혔으나 회사 귀속 규칙을 적용한 결과가 0건인
     * 경우이며, 이는 측정된 0이지 미수집이 아니다.</p>
     */
    COLLECTED,
    /** 수집 성공, 정해진 질의·기간에서 0건. */
    EMPTY,
    /** 일부만 수집. */
    PARTIAL,
    /** 자격정보 미구성으로 호출하지 않음. 수집 실패가 아니다. */
    NOT_CONFIGURED,
    /** 인증 실패. */
    AUTH_REQUIRED,
    /** 호출 한도 초과. */
    RATE_LIMITED,
    /** 차단·리다이렉트. */
    ACCESS_BLOCKED,
    /** 그 외 실패. */
    FAILED,
    /** 출원인 별칭이 실재하는지 확인되지 않음. 0건이 아니다. */
    ALIAS_UNVERIFIED;

    /**
     * 관측값을 숫자로 읽을 수 있는 상태인지 여부.
     *
     * <p>이 값이 {@code false}면 {@code value}는 {@code NULL}이며 0으로 환산하거나
     * 집계 분모에 넣지 않는다.</p>
     */
    public boolean hasObservedValue() {
        return this == COLLECTED || this == EMPTY;
    }
}
