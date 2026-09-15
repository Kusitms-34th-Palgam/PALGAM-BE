package com.palgam.api.block;

import com.palgam.api.block.dto.BlockListResponse;
import com.palgam.api.block.dto.BlockCountsResponse;
import com.palgam.application.block.BlockQueryService;
import com.palgam.global.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/blocks")
@Validated
@Tag(name = "Block", description = "시드 풀 블록 조회")
public class BlockController {

    private static final int MAX_PAGE_SIZE = 100;

    private final BlockQueryService blockQueryService;

    public BlockController(BlockQueryService blockQueryService) {
        this.blockQueryService = blockQueryService;
    }

    @GetMapping
    @Operation(
            summary = "블록 목록 조회",
            description = """
                    블록을 페이지 단위로 조회한다. 점수는 Block마다 최신 version 분석 값이다.
                    overallScore가 null이면 미산출이고 0.00은 측정된 값이다.
                    coverage가 1.00 미만이면 일부 축만 반영된 부분 점수이며 scoreStatus가 PARTIAL이다.
                    """)
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<BlockListResponse> findBlocks(
            @AuthenticationPrincipal Long memberId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(MAX_PAGE_SIZE) int size) {
        return ApiResponse.ok(blockQueryService.findBlocks(memberId, page, size));
    }

    @GetMapping("/counts")
    @Operation(
            summary = "연관성 유형별 블록 개수 조회",
            description = """
                    LG 연관성 유형별 블록 수를 반환한다. 0건인 유형도 생략하지 않는다.
                    연관성이 정해지지 않은 블록은 UNCLASSIFIED로만 집계한다.
                    """)
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<BlockCountsResponse> countBlocks() {
        return ApiResponse.ok(blockQueryService.countByRelationType());
    }
}
