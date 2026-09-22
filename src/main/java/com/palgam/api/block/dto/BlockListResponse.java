package com.palgam.api.block.dto;

import java.util.List;

/**
 * 목록 한 페이지.
 *
 * <p>각 행의 점수는 상세 조회와 같은 Block별 최대 {@code version}의
 * {@code block_detail_snapshot} 원시값이다.
 *
 * @param totalCount 필터를 만족하는 전체 Block 수. 현재 페이지 건수가 아니다.
 * @param assessmentNotice 기존 클라이언트 호환 필드다. 과거 목록 수준 안내 문구 조건은
 *     폐기했으므로 조건과 무관하게 항상 {@code null}이다.
 */
public record BlockListResponse(
        List<BlockSummaryResponse> items,
        long totalCount,
        int page,
        int size,
        String assessmentNotice
) {
}
