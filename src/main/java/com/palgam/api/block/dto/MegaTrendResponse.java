package com.palgam.api.block.dto;

import com.palgam.domain.trend.MegaTrend;

public record MegaTrendResponse(String code, String name) {

    public static MegaTrendResponse from(MegaTrend megaTrend) {
        return new MegaTrendResponse(megaTrend.getCode(), megaTrend.getName());
    }
}
