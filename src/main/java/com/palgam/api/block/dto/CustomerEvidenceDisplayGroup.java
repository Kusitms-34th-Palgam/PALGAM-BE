package com.palgam.api.block.dto;

/** 고객 근거 출처를 화면에 표시하는 BE 소유 그룹과 라벨이다. */
public enum CustomerEvidenceDisplayGroup {
    COMMUNITY("커뮤니티"),
    USER_REVIEW("사용 후기"),
    PRODUCT_ARTICLE("제품 기사"),
    TECHNICAL("기술 근거"),
    MARKET("시장 자료");

    private final String label;

    CustomerEvidenceDisplayGroup(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
