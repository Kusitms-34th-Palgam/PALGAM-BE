package com.palgam.domain.collection;

import com.palgam.domain.common.BusinessDivision;
import java.time.Instant;

/** 카테고리별 급상승 추이 집계용. {@code Block.businessDivision}은 NOT NULL이라 전부 대상이다. */
public record BlockBusinessDivisionCreatedAt(BusinessDivision businessDivision, Instant createdAt) {
}
