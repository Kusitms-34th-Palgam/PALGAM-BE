package com.palgam.api.dashboard.dto;

import java.util.List;

public record TopSignalsResponse(
        List<TopSignalItemResponse> items
) {
}
