package com.palgam.api.bookmark.dto;

import com.palgam.domain.common.BusinessDivision;
import java.math.BigDecimal;
import java.util.List;

public record BookmarkItemResponse(
        Long id,
        String title,
        BusinessDivision businessDivision,
        List<String> keywords,
        BigDecimal overallScore,
        String assessmentNotice
) {
}
