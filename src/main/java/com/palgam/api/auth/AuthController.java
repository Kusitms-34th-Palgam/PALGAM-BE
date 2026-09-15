package com.palgam.api.auth;

import com.palgam.api.auth.dto.LoginRequest;
import com.palgam.api.auth.dto.LoginResponse;
import com.palgam.api.auth.dto.RefreshRequest;
import com.palgam.api.auth.dto.RefreshResponse;
import com.palgam.application.auth.AuthService;
import com.palgam.global.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Auth", description = "로그인/refresh/로그아웃")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    @Operation(summary = "로그인", description = "lgUserId + password로 로그인해 accessToken/refreshToken을 발급받는다.")
    public ApiResponse<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.ok(authService.login(request));
    }

    @PostMapping("/refresh")
    @Operation(summary = "accessToken 재발급", description = "refreshToken으로 새 accessToken을 받는다. refreshToken 자체는 재발급하지 않는다(rotation 없음).")
    public ApiResponse<RefreshResponse> refresh(@Valid @RequestBody RefreshRequest request) {
        return ApiResponse.ok(authService.refresh(request));
    }

    @PostMapping("/logout")
    @Operation(summary = "로그아웃", description = "인증된 사용자의 모든 활성 refreshToken을 revoke한다. accessToken은 만료 전까지는 유효하다.")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<Void> logout(@AuthenticationPrincipal Long memberId) {
        authService.logout(memberId);
        return ApiResponse.ok();
    }
}
