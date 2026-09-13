package com.palgam.domain.collection;

import lombok.*;

import jakarta.persistence.*;
/** 수집 근거의 원문 여부. */
public enum SourceType {
    ORIGINAL,
    SEARCH_RESULT
}
