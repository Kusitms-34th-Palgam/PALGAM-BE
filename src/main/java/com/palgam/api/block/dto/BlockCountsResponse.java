package com.palgam.api.block.dto;

import java.util.List;

/**
 * @param totalCount 미분류를 포함한 전체 Block 수. {@code counts}의 합과 같다.
 */
public record BlockCountsResponse(long totalCount, List<RelationTypeCount> counts) {

    /**
     * @param relationType {@code FUTURE}/{@code INNOVATION}/{@code STABLE}/{@code EXPANSION}/{@code UNCLASSIFIED}
     */
    public record RelationTypeCount(String relationType, long count) {
    }
}
