package com.palgam.api.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @Schema(description = "MY LG ID 로그인 아이디(사번)", example = "dohyeon.park")
        @NotBlank String lgUserId,

        @Schema(description = "비밀번호")
        @NotBlank String password,

        @Schema(description = "true면 refreshToken 만료를 14일로, false(기본)면 1일로 발급한다")
        boolean autoLogin
) {
}
