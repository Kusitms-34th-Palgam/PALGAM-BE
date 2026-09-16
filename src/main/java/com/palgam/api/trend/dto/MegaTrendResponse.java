package com.palgam.api.trend.dto;

import com.palgam.domain.trend.MegaTrend;

public record MegaTrendResponse(Long id, String name) {

    public static MegaTrendResponse from(MegaTrend megaTrend) {
        return new MegaTrendResponse(megaTrend.getId(), megaTrend.getName());
    }
}
