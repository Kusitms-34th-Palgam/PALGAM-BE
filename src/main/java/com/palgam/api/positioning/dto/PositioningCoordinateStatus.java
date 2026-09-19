package com.palgam.api.positioning.dto;

import com.palgam.domain.positioning.CoordinateStatus;

/**
 * 화면이 읽는 좌표 상태.
 *
 * <p>3C 판정 6종에 {@link #UNAVAILABLE}을 더한 것이다. 좌표가 아직 산출되지 않은 Block과
 * 산출을 시도했으나 만들 수 없는 Block은 사용자에게 다른 이야기이므로 같은 값으로 묶지 않는다.
 * 판정 자체를 다시 계산하지 않고 저장된 값을 옮기기만 한다.</p>
 */
public enum PositioningCoordinateStatus {

    READY,
    READY_PARTIAL_BASIS,
    LOW_ACTIVITY,
    PARTIAL,
    OUT_OF_SCOPE,
    NOT_COMPARABLE,
    /** 3C 결과 자체가 없다. 좌표를 만들 수 없다는 판정과 구분한다. */
    UNAVAILABLE;

    public static PositioningCoordinateStatus from(CoordinateStatus status) {
        return status == null ? UNAVAILABLE : valueOf(status.name());
    }
}
