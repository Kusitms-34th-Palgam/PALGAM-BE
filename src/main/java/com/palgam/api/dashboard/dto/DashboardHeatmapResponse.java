package com.palgam.api.dashboard.dto;

import java.util.List;

public record DashboardHeatmapResponse(
        List<HeatmapRowResponse> rows,
        List<HeatmapColumnTotalResponse> columnTotals
) {
}
