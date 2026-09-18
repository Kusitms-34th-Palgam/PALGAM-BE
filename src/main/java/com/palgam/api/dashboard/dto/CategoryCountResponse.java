package com.palgam.api.dashboard.dto;

import com.palgam.domain.collection.RelationType;

public record CategoryCountResponse(
        RelationType relationType,
        long count
) {
}
