package com.palgam.domain.collection;

/** 연관성 유형별 Block 수. {@code relationType}이 {@code null}이면 미분류다. */
public record BlockRelationTypeCount(RelationType relationType, long count) {
}
