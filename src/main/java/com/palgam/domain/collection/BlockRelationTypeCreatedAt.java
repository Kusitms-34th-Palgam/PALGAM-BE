package com.palgam.domain.collection;

import java.time.Instant;

/** 카테고리별 급상승 추이 집계용. {@code relationType}이 있는 Block만 대상이다. */
public record BlockRelationTypeCreatedAt(RelationType relationType, Instant createdAt) {
}
