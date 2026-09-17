package com.palgam.api.bookmark.dto;

import com.palgam.domain.collection.RelationType;
import java.util.List;

public record BookmarkItemResponse(
        Long id,
        String title,
        RelationType relationType,
        List<String> keywords,
        Object lgConnection
) {
}
