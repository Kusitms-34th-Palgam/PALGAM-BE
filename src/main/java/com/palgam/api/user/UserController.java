package com.palgam.api.user;

import com.palgam.api.user.dto.RecentSignalResponse;
import com.palgam.api.user.dto.UpdateDepartmentRequest;
import com.palgam.api.user.dto.UpdateDepartmentResponse;
import com.palgam.api.user.dto.UserMeResponse;
import com.palgam.application.user.UserCommandService;
import com.palgam.application.user.UserQueryService;
import com.palgam.domain.common.BusinessDivision;
import com.palgam.global.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
@Tag(name = "User", description = "내 정보 조회/변경")
public class UserController {

    private final UserQueryService userQueryService;
    private final UserCommandService userCommandService;

    public UserController(UserQueryService userQueryService, UserCommandService userCommandService) {
        this.userQueryService = userQueryService;
        this.userCommandService = userCommandService;
    }

    @GetMapping("/me")
    @Operation(summary = "내 정보 조회", description = "accessToken으로 인증된 사용자 본인의 이름/이메일/소속 사업부를 반환한다.")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<UserMeResponse> me(@AuthenticationPrincipal Long userId) {
        return ApiResponse.ok(userQueryService.getMe(userId));
    }

    @PatchMapping("/me/department")
    @Operation(summary = "내 소속 사업부 변경", description = "accessToken으로 인증된 사용자 본인의 소속 사업부를 변경한다.")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<UpdateDepartmentResponse> updateDepartment(
            @AuthenticationPrincipal Long userId, @Valid @RequestBody UpdateDepartmentRequest request) {
        return ApiResponse.ok(userCommandService.updateDepartment(userId, request.businessDivision()));
    }

    @GetMapping("/me/recent-signals")
    @Operation(summary = "최근 본 블록 목록 조회",
            description = "accessToken으로 인증된 사용자 본인이 최근 조회한 Block 최신 20개를 viewedAt 내림차순으로 반환한다. "
                    + "businessDivision을 지정하면 그 사업부의 Block만 필터링한 뒤 그 안에서 최신 20개를 반환한다.")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<List<RecentSignalResponse>> recentSignals(
            @AuthenticationPrincipal Long userId,
            @RequestParam(required = false) BusinessDivision businessDivision) {
        return ApiResponse.ok(userQueryService.getRecentSignals(userId, businessDivision));
    }
}
