package com.palgam.api.comment.dto;

import java.time.Instant;

public record CommentItemResponse(
        Long id,
        Long blockId,
        String blockTitle,
        String authorName,
        String content,
        Instant createdAt,
        boolean isDeletable
) {
}
