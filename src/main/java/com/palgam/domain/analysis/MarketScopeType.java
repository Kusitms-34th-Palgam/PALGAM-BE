package com.palgam.domain.analysis;

import com.fasterxml.jackson.annotation.JsonValue;

/** AI가 시드 제품과 시장 정의의 일치 정도를 판정한 결과. */
public enum MarketScopeType {
    DIRECT("direct"),
    ADJACENT("adjacent"),
    UNRESOLVED("unresolved");

    private final String value;

    MarketScopeType(String value) {
        this.value = value;
    }

    @JsonValue
    public String value() {
        return value;
    }
}
