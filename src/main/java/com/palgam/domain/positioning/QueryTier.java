package com.palgam.domain.positioning;

/**
 * 관측에 사용한 질의 계층.
 *
 * <p>뉴스는 카테고리가 활발한지(X축)와 LG가 그 기능을 하고 있는지(Y축)를 다른
 * 질의로 측정한다. 두 질의는 문자열도 건수도 다르므로 관측을 계층별로 나눠
 * 보존해야 좌표를 재현할 수 있다. 특허·제품은 계층이 없으므로 {@link #CATEGORY}만 쓴다.</p>
 */
public enum QueryTier {

    /** 제품 카테고리 수준 질의. 경쟁사 시장 활동성(X축) 입력. */
    CATEGORY,
    /** 기능 특이 수준 질의. LG 상대 결핍(Y축) 입력. */
    FEATURE
}
