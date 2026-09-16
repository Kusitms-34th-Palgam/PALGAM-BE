package com.palgam.domain.positioning;

/**
 * 실행별 좌표 계산 결과의 판정.
 *
 * <p>판정의 정본은 PALGAM-AI {@code docs/specs/competitive-positioning.md}이며 이
 * 저장소는 판정을 다시 계산하지 않는다.</p>
 */
public enum CoordinateStatus {

    /** 세 지표를 모두 측정한 좌표. */
    READY,
    /** 측정한 지표만으로 만든 좌표. 제외된 가중치를 함께 표시해야 한다. */
    READY_PARTIAL_BASIS,
    /** 수집이 불완전해 좌표를 만들지 않았다. */
    PARTIAL,
    /** 시장 활동성이 임계값 미만. X만 유효하며 Y는 표시하지 않는다. */
    LOW_ACTIVITY,
    /** 경쟁 활동은 있으나 LG 사업 영역이 아니다. */
    OUT_OF_SCOPE,
    /** 제품·제조사·경쟁군이 식별되지 않는다. */
    NOT_COMPARABLE
}
