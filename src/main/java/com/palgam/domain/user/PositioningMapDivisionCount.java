package com.palgam.domain.user;

import com.palgam.domain.common.BusinessDivision;

/** 포지셔닝 맵별·사업부별 Block 수 집계 결과. */
public record PositioningMapDivisionCount(Long mapId, BusinessDivision businessDivision, long count) {
}
