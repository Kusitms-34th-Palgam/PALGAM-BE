package com.palgam.domain.positioning;

/**
 * 뉴스 기사를 회사에 귀속시킨 기준.
 *
 * <p>같은 수집에서 세 기준이 모두 계산되며, 어떤 기준을 좌표 입력으로 썼는지는
 * 실행마다 하나로 고정된다. 기준을 바꾸면 {@code formulaVersion}이 달라지므로
 * 서로 다른 기준의 좌표를 같은 지도에서 비교하지 않는다.</p>
 */
public enum NewsAttribution {

    /** 회사 별칭이 제목에 있고 지표 용어가 한 덩어리로 일치. */
    STRICT,
    /** 회사 별칭이 제목에 있고 지표 용어의 각 부분이 모두 등장. */
    TOKEN,
    /** 회사 별칭이 제목이나 요약 어디든 있고 지표 용어의 각 부분이 모두 등장. */
    LOOSE
}
