package com.palgam.domain.collection;

/** 전체 Block.keywords 등장 횟수 집계용 네이티브 쿼리 투영. */
public interface KeywordCount {

    String getName();

    Long getCount();
}
