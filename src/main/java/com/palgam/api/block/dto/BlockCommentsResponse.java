package com.palgam.api.block.dto;

import java.util.List;

/**
 * 댓글 정보.
 *
 * <p>{@code items}의 요소 구조(작성자·내용·시각 필드와 조회 건수 상한)는 아직 확정되지
 * 않았다(docs/specs/blocks-api.md "확정 필요"). 구조가 정해질 때까지 {@code items}는 항상
 * 빈 배열이며 {@code totalCount}만 실제 값을 반환한다.
 */
public record BlockCommentsResponse(long totalCount, List<Object> items) {

    public static BlockCommentsResponse countOnly(long totalCount) {
        return new BlockCommentsResponse(totalCount, List.of());
    }
}
