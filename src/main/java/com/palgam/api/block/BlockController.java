package com.palgam.api.block;

import com.palgam.api.block.dto.BlockListResponse;
import com.palgam.api.block.dto.BlockCountsResponse;
import com.palgam.api.block.dto.BlockDetailResponse;
import com.palgam.application.block.BlockQueryService;
import com.palgam.application.bookmark.BookmarkService;
import com.palgam.global.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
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
    private final BookmarkService bookmarkService;

    public BlockController(BlockQueryService blockQueryService, BookmarkService bookmarkService) {
        this.blockQueryService = blockQueryService;
        this.bookmarkService = bookmarkService;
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

    @GetMapping("/{blockId}")
    @Operation(
            summary = "블록 상세 조회",
            description = """
                    블록 상세와 최신 분석, 5축 평가, 트렌드 근거, 댓글 정보를 조회한다.
                    분석이나 댓글이 없어도 200으로 응답하며 null과 빈 배열로 구분한다.
                    댓글 요소 구조는 미확정이라 items는 현재 항상 빈 배열이고 totalCount만 실제 값이다.
                    """)
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<BlockDetailResponse> findBlock(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long blockId) {
        return ApiResponse.ok(blockQueryService.findBlock(memberId, blockId));
    }

    @PostMapping("/{blockId}/bookmark")
    @Operation(summary = "블록 북마크 등록",
            description = "인증된 사용자 본인 기준으로 블록을 북마크한다. 이미 북마크돼 있어도 에러 없이 성공한다.")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<Void> registerBookmark(@AuthenticationPrincipal Long memberId, @PathVariable Long blockId) {
        bookmarkService.register(memberId, blockId);
        return ApiResponse.ok();
    }

    @DeleteMapping("/{blockId}/bookmark")
    @Operation(summary = "블록 북마크 해제",
            description = "인증된 사용자 본인의 북마크만 해제한다. 북마크돼 있지 않아도 에러 없이 성공한다.")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<Void> unregisterBookmark(@AuthenticationPrincipal Long memberId, @PathVariable Long blockId) {
        bookmarkService.unregister(memberId, blockId);
        return ApiResponse.ok();
    }
}
