package com.palgam.api.user.dto;

import com.palgam.domain.common.BusinessDivision;
import com.palgam.domain.user.User;
import io.swagger.v3.oas.annotations.media.Schema;

public record UserMeResponse(
        Long id,
        String lgUserId,
        String name,
        @Schema(description = "없으면 null") String email,
        @Schema(description = "소속 사업부 코드. 없으면 null(미배정)") BusinessDivision businessDivision
) {

    public static UserMeResponse from(User user) {
        return new UserMeResponse(
                user.getId(), user.getLgUserId(), user.getName(), user.getEmail(), user.getBusinessDivision());
    }
}
