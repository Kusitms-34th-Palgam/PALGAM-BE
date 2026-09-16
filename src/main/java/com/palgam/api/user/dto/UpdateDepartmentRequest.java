package com.palgam.api.user.dto;

import com.palgam.domain.common.BusinessDivision;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record UpdateDepartmentRequest(
        @Schema(description = "소속 사업부 코드 (docs/specs/persistence-erd.md의 BusinessDivision 계약 참고)")
        @NotNull
        BusinessDivision businessDivision
) {
}
