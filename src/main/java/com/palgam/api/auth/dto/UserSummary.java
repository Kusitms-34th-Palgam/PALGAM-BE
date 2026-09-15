package com.palgam.api.auth.dto;

import com.palgam.domain.user.User;
import com.palgam.domain.common.BusinessDivision;

public record UserSummary(
        Long id,
        String lgUserId,
        String name,
        BusinessDivision businessDivision
) {

    public static UserSummary from(User user) {
        return new UserSummary(user.getId(), user.getLgUserId(), user.getName(), user.getBusinessDivision());
    }
}
