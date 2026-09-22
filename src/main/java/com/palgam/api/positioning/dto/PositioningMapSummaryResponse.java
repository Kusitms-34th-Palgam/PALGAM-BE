package com.palgam.api.positioning.dto;

import com.palgam.domain.common.BusinessDivision;
import java.time.Instant;
import java.util.Map;

/**
 * 목록 한 행.
 *
 * <p>{@code divisionCounts}는 사업부 4종을 모두 포함한다. 포함 Block이 없는 사업부를 빼면 화면이
 * "0"과 "모르는 값"을 구분할 수 없다.</p>
 */
public record PositioningMapSummaryResponse(
        Long id,
        String name,
        long blockCount,
        Map<BusinessDivision, Long> divisionCounts,
        Instant createdAt,
        Instant updatedAt
) {
}
