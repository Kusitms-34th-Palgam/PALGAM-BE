package com.palgam.domain.analysis;

import lombok.*;

import jakarta.persistence.*;
/** 분석 축의 근거 충족 상태. */
public enum AssessmentStatus {
    UNASSESSED,
    INSUFFICIENT,
    SUPPORTED,
    MIXED,
    COUNTER_ONLY
}
