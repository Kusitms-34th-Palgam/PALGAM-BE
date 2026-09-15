package com.palgam.domain.user;

/** Block별 댓글 수 집계 결과. */
public record BlockCommentCount(Long blockId, long count) {
}
