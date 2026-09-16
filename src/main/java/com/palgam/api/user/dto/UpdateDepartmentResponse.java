package com.palgam.api.user.dto;

import com.palgam.domain.common.BusinessDivision;

public record UpdateDepartmentResponse(
        BusinessDivision businessDivision
) {
}
