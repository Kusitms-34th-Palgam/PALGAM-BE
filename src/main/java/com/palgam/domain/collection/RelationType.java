package com.palgam.domain.collection;

import lombok.*;

import jakarta.persistence.*;
/** Block과 제품·시장 관계의 분류. */
public enum RelationType {
    FUTURE,
    INNOVATION,
    STABLE,
    EXPANSION
}
