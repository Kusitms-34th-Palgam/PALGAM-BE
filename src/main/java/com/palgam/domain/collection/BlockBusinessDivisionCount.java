package com.palgam.domain.collection;

import com.palgam.domain.common.BusinessDivision;

/** 사업부별 Block 수. {@code businessDivision}은 NOT NULL이라 미분류 행이 없다. */
public record BlockBusinessDivisionCount(BusinessDivision businessDivision, long count) {
}
