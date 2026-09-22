package com.palgam.api.positioning.dto;

/**
 * 화면이 읽는 좌표 상태.
 *
 * <p>좌표는 최신 {@code block_detail_snapshot}의 시장성(X)과 LG 기회도(Y)에서 온다. 두 점수가
 * 모두 있으면 {@link #READY}, 최신 스냅샷이 없거나 한쪽이라도 비면 {@link #UNAVAILABLE}이다.
 * 점수를 다시 계산하지 않고 저장된 값을 옮기기만 한다.</p>
 */
public enum PositioningCoordinateStatus {

    /** 시장성과 LG 기회도를 모두 가진 좌표. */
    READY,
    /** 좌표 한 쌍을 세울 수 없다. */
    UNAVAILABLE
}
