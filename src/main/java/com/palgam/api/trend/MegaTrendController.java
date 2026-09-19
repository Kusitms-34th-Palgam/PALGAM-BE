package com.palgam.api.trend;

import com.palgam.api.trend.dto.MegaTrendResponse;
import com.palgam.application.trend.MegaTrendService;
import com.palgam.global.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/megatrend")
@Tag(name = "MegaTrend", description = "메가트렌드 목록 조회")
public class MegaTrendController {

    private final MegaTrendService megaTrendService;

    public MegaTrendController(MegaTrendService megaTrendService) {
        this.megaTrendService = megaTrendService;
    }

    @GetMapping
    @Operation(summary = "메가트렌드 목록 조회", description = "고정된 메가트렌드 목록을 sortOrder 순서대로 반환한다.")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<List<MegaTrendResponse>> megatrends() {
        return ApiResponse.ok(megaTrendService.list());
    }
}
