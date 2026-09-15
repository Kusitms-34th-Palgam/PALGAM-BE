package com.palgam.api.user;

import com.palgam.api.user.dto.UserMeResponse;
import com.palgam.application.user.UserQueryService;
import com.palgam.global.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
@Tag(name = "User", description = "내 정보 조회")
public class UserController {

    private final UserQueryService userQueryService;

    public UserController(UserQueryService userQueryService) {
        this.userQueryService = userQueryService;
    }

    @GetMapping("/me")
    @Operation(summary = "내 정보 조회", description = "accessToken으로 인증된 사용자 본인의 이름/이메일/소속 사업부를 반환한다.")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<UserMeResponse> me(@AuthenticationPrincipal Long userId) {
        return ApiResponse.ok(userQueryService.getMe(userId));
    }
}
