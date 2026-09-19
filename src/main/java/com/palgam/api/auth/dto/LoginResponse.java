package com.palgam.api.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record LoginResponse(
        @Schema(description = "요청 인증용 JWT. 30분 만료") String accessToken,
        @Schema(description = "accessToken 재발급용 opaque 토큰. autoLogin 여부에 따라 1일 또는 14일 만료") String refreshToken,
        UserSummary user
) {
}
