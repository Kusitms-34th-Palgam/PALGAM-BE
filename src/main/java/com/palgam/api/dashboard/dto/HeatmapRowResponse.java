package com.palgam.api.dashboard.dto;

import java.util.List;

public record HeatmapRowResponse(
        String megaTrend,
        List<HeatmapCellResponse> cells,
        long rowTotal
) {
}
