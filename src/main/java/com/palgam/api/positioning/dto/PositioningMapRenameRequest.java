package com.palgam.api.positioning.dto;

/** 이름 수정 요청. 저장과 달리 이름 생략을 허용하지 않는다. */
public record PositioningMapRenameRequest(String name) {
}
