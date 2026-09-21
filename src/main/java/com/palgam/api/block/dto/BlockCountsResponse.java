package com.palgam.api.block.dto;

import com.palgam.domain.common.BusinessDivision;
import java.util.List;

/**
 * @param totalCount 전체 Block 수. {@code counts}의 합과 같다.
 */
public record BlockCountsResponse(long totalCount, List<BusinessDivisionCount> counts) {

    /**
     * @param businessDivision {@code LIVING_SOLUTION}/{@code KITCHEN_SOLUTION}/{@code BUILTIN_COOKING}/{@code COMPONENT_SOLUTION}
     */
    public record BusinessDivisionCount(BusinessDivision businessDivision, long count) {
    }
}
