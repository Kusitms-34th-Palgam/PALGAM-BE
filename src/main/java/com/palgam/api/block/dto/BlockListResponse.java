package com.palgam.api.block.dto;

import java.util.List;

/**
 * @param totalCount 필터를 만족하는 전체 Block 수. 현재 페이지 건수가 아니다.
 * @param assessmentNotice 목록 수준 안내 문구. 해당 조건이 없으면 {@code null}.
 */
public record BlockListResponse(
        List<BlockSummaryResponse> items,
        long totalCount,
        int page,
        int size,
        String assessmentNotice
) {
}
