package com.palgam.domain.collection;

import com.palgam.domain.common.BusinessDivision;
import java.math.BigDecimal;

/** 주목할 시드 순위용. 최신 분석에 overallScore가 있는 Block만 대상이다. */
public record BlockTopSignalRow(
        Long id, String title, BusinessDivision businessDivision, BigDecimal overallScore) {
}
