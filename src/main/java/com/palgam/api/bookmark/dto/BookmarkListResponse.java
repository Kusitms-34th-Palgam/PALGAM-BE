package com.palgam.api.bookmark.dto;

import java.util.List;

public record BookmarkListResponse(
        List<BookmarkItemResponse> items,
        long totalCount,
        String assessmentNotice
) {
}
