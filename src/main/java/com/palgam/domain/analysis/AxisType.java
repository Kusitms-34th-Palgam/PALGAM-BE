package com.palgam.domain.analysis;

import lombok.*;

import jakarta.persistence.*;
/** Block 분석에서 평가하는 다섯 가지 판단 축. */
public enum AxisType {
    PAIN,
    ATTENTION,
    PRODUCT,
    TECHNOLOGY,
    COMMITMENT
}
