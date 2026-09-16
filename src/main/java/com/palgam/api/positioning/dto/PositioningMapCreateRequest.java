package com.palgam.api.positioning.dto;

import java.util.List;

/** 맵 저장 요청. {@code name}이 없거나 공백뿐이면 서버가 기본명을 적용한다. */
public record PositioningMapCreateRequest(String name, List<Long> blockIds) {
}
