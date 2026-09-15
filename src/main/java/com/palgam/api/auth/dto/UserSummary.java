package com.palgam.api.auth.dto;

import com.palgam.domain.user.User;

public record UserSummary(
        Long id,
        String lgUserId,
        String name,
        String businessDivision
) {

    public static UserSummary from(User user) {
        return new UserSummary(user.getId(), user.getLgUserId(), user.getName(), user.getBusinessDivision());
    }
}
