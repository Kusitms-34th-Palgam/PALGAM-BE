package com.palgam.api.block;

import com.palgam.api.block.dto.BlockListResponse;
import com.palgam.api.block.dto.BlockCountsResponse;
import com.palgam.api.block.dto.BlockDetailResponse;
import com.palgam.application.block.BlockDetailQueryService;
import com.palgam.application.block.BlockQueryService;
import com.palgam.application.bookmark.BookmarkService;
import com.palgam.global.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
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
    private final BlockDetailQueryService blockDetailQueryService;
    private final BookmarkService bookmarkService;

    public BlockController(BlockQueryService blockQueryService,
                           BlockDetailQueryService blockDetailQueryService,
                           BookmarkService bookmarkService) {
        this.blockQueryService = blockQueryService;
        this.blockDetailQueryService = blockDetailQueryService;
        this.bookmarkService = bookmarkService;
    }

    @GetMapping
    @Operation(
            summary = "블록 목록 조회",
            description = """
                    블록을 페이지 단위로 조회한다. 점수는 상세와 같은 Block마다 최대 version 상세 스냅샷의 원시값이다.
                    스냅샷 status가 READY이고 점수가 있으면 coverage 1.00과 SCORED로, 그 외 상태와 스냅샷 없음은
                    overallScore와 coverage가 null이고 PENDING으로 반환한다. PARTIAL 점수를 만들지 않는다.
                    overallScore가 null이면 미산출이고 0.00은 측정된 값이다.
                    정렬은 스냅샷 점수 내림차순이며 점수가 없는 블록은 마지막, 같은 점수는 id 내림차순이다.
                    assessmentNotice는 기존 클라이언트 호환 필드이며 항상 null이다.
                    keyword를 지정하면 title에 그 문자열이 포함된(대소문자 무시) Block만 반환한다.
                    """)
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<BlockListResponse> findBlocks(
            @AuthenticationPrincipal Long memberId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(MAX_PAGE_SIZE) int size,
            @RequestParam(required = false) String keyword) {
        return ApiResponse.ok(blockQueryService.findBlocks(memberId, page, size, keyword));
    }

    @GetMapping("/counts")
    @Operation(
            summary = "사업부별 블록 개수 조회",
            description = """
                    사업부별 블록 수를 반환한다. 0건인 사업부도 생략하지 않는다.
                    businessDivision은 NOT NULL이므로 미분류 집계 키가 없고 counts의 합은 totalCount와 같다.
                    """)
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<BlockCountsResponse> countBlocks() {
        return ApiResponse.ok(blockQueryService.countByBusinessDivision());
    }

    @GetMapping("/{blockId}")
    @Operation(
            summary = "블록 상세 조회",
            description = """
                    고객 근거, 시장, LG 기회도를 한 번에 조회한다. overall은 목록의 overallScore와 같은 Block별 최대 version
                    상세 스냅샷 행에서 읽으므로 목록과 상세의 점수 원천이 하나다. 모든 점수는 0~100이다.
                    상세 스냅샷이 없어도 PENDING 상태로 200 응답한다.
                    businessType은 기존 Block의 사업부 코드이며 축약 코드로 변환하지 않는다.
                    시장 범위와 성장 추이 문구, 성장률 변화는 서버가 결정한다.
                    growthRateChangePp는 forecastCagr - recentGrowth(%p)이며 두 값이 모두 있을 때만 반환한다.
                    카드 펼침과 접힘은 클라이언트가 처리한다.
                    """,
            responses = @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "최신 상세 스냅샷",
                    content = @Content(examples = @ExampleObject(
                            name = "READY 상세",
                            value = """
                                    {
                                      "success": true,
                                      "data": {
                                        "id": 101,
                                        "name": "로봇팔을 탑재한 로봇청소기",
                                        "businessType": "LIVING_SOLUTION",
                                        "keywords": ["로봇청소기", "로봇팔"],
                                        "bookmarked": true,
                                        "overall": {"score": 74.17, "status": "READY", "summary": "종합 판단"},
                                        "customerEvidence": {
                                          "score": 70.00,
                                          "axes": [
                                            {"name": "PAIN", "score": 70.00, "reason": "반복 근거 확인", "tone": "POSITIVE"},
                                            {"name": "ATTENTION", "score": 72.00, "reason": "관심 증가 확인", "tone": "POSITIVE"},
                                            {"name": "PRODUCT", "score": 68.00, "reason": "제품 사례 확인", "tone": "NEUTRAL"},
                                            {"name": "TECHNOLOGY", "score": 71.00, "reason": "기술 적용 가능성 확인", "tone": "POSITIVE"},
                                            {"name": "COMMITMENT", "score": 69.00, "reason": "구매 의향 근거 확인", "tone": "NEUTRAL"}
                                          ],
                                          "channels": ["naver_blog"],
                                          "sourceCounts": [
                                            {"displayGroup": "COMMUNITY", "label": "커뮤니티", "count": 1,
                                             "sourceTypes": [{"sourceType": "BLOG_POST", "count": 1}]}
                                          ],
                                          "totalEvidenceCount": 1,
                                          "evidence": [{"title": "사용자 불편 근거", "date": "2026-09-01", "summary": "요약", "url": "https://example.com/evidence", "sourceType": "BLOG_POST", "displayGroup": "COMMUNITY"}]
                                        },
                                        "market": {
                                          "score": 77.50,
                                          "name": "신발 관리 시장",
                                          "scope": "글로벌",
                                          "taxonomy": "가정용 서비스 로봇 > 로봇청소기",
                                          "mappingLevel": "product_family",
                                          "mappingRationale": "시드 제품군과 동일한 로봇청소기 시장 정의를 사용했습니다.",
                                          "scopeType": "direct",
                                          "scopeLabel": "일치하는 시장",
                                          "researchStatus": "complete",
                                          "geography": "글로벌",
                                          "currency": "USD",
                                          "baseYear": 2025,
                                          "currentSize": {"year": 2025, "value": 123.45, "unit": "USD_MILLION"},
                                          "historicalCagr": null,
                                          "historicalCagrNote": "비교 가능한 과거 데이터 없음",
                                          "recentGrowth": 8.4,
                                          "recentGrowthPeriod": "2024-2025",
                                          "forecastCagr": 10.2,
                                          "growthRateChangePp": 1.8,
                                          "growthTrend": "ACCELERATING",
                                          "growthTrendLabel": "가속",
                                          "series": [{"year": 2025, "value": 123.45, "unit": "USD_MILLION"}],
                                          "source": {"name": "시장 보고서", "url": "https://example.com/market"}
                                        },
                                        "lgOpportunity": {
                                          "score": 75.00,
                                          "gapStatus": "CONFIRMED",
                                          "judgment": "시장 진입 검토",
                                          "technologyFit": 80.00,
                                          "customerChannelFit": 70.00,
                                          "portfolioFit": 65.00,
                                          "business": "생활가전",
                                          "customerTask": "신발 관리",
                                          "productGap": "전용 제품 없음",
                                          "competitorActivity": "경쟁 제품 출시 증가",
                                          "relatedProducts": [{"name": "스타일러", "status": "CONFIRMED", "url": "https://example.com/lg-product"}],
                                          "relatedTechnologies": [{"name": "히트펌프", "status": "CONFIRMED", "url": "https://example.com/lg-technology"}],
                                          "internalChecks": [{"type": "competitorComparison", "status": "COMPLETE", "note": "LG 및 경쟁사 4곳 확인"}]
                                        }
                                      }
                                    }
                                    """))))
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<BlockDetailResponse> findBlock(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long blockId) {
        return ApiResponse.ok(blockDetailQueryService.findBlock(memberId, blockId));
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
