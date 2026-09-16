package com.palgam.domain.positioning;

/** 관측 근거의 종류. */
public enum ObservationEvidenceType {

    /** 공식 제품·카탈로그 근거. 제품 관측 {@code 1}은 이 근거 없이 저장하지 않는다. */
    OFFICIAL_PRODUCT,
    /** 뉴스 기사 근거. */
    NEWS_ARTICLE,
    /** 특허 검색 근거. */
    PATENT_SEARCH
}
