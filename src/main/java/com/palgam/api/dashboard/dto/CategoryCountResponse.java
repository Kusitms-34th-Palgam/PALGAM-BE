package com.palgam.api.dashboard.dto;

import com.palgam.domain.common.BusinessDivision;

public record CategoryCountResponse(
        BusinessDivision businessDivision,
        long count
) {
}
