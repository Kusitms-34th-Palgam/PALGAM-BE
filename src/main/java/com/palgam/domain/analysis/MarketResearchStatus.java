package com.palgam.domain.analysis;

import com.fasterxml.jackson.annotation.JsonValue;

/** 시장 조사의 수집 완결성. 상세 점수 상태와 다른, AI 원시 결과의 상태다. */
public enum MarketResearchStatus {
    COMPLETE("complete"),
    PARTIAL("partial"),
    FAILED("failed");

    private final String value;

    MarketResearchStatus(String value) {
        this.value = value;
    }

    @JsonValue
    public String value() {
        return value;
    }
}
