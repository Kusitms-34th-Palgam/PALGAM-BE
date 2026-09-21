package com.palgam.api.bookmark;

import com.palgam.api.bookmark.dto.BookmarkListResponse;
import com.palgam.application.bookmark.BookmarkService;
import com.palgam.global.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/bookmarks")
@Tag(name = "Bookmark", description = "북마크 목록 조회")
public class BookmarkController {

    private final BookmarkService bookmarkService;

    public BookmarkController(BookmarkService bookmarkService) {
        this.bookmarkService = bookmarkService;
    }

    @GetMapping
    @Operation(summary = "북마크 목록 조회",
            description = "인증된 사용자 본인이 북마크한 Block 목록을 최근 북마크한 순으로 반환한다. "
                    + "각 항목에는 사업부와 최신 종합점수가 포함되고, 목록에는 블록 목록과 동일한 "
                    + "잠정평가 안내가 포함된다. keyword를 주면 title/summary/keywords 중 하나라도 "
                    + "부분일치하는 것만 반환한다.")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<BookmarkListResponse> bookmarks(
            @AuthenticationPrincipal Long userId,
            @Parameter(description = "title/summary/keywords 부분일치 검색어. 생략하면 전체 반환")
            @RequestParam(required = false) String keyword) {
        return ApiResponse.ok(bookmarkService.list(userId, keyword));
    }
}
