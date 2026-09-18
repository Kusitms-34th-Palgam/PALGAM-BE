package com.palgam.global.error;

import org.springframework.http.HttpStatus;

/**
 * 에러 코드는 {@code DOMAIN_NNN} 형식으로 고정한다.
 * 한번 부여한 코드 문자열은 클라이언트 계약이므로 재사용하거나 의미를 바꾸지 않는다.
 *
 */
public enum ErrorCode {

    // COMMON
    INVALID_INPUT("COMMON_001", "잘못된 입력입니다.", HttpStatus.BAD_REQUEST),
    INVALID_JSON("COMMON_002", "요청 본문 형식이 올바르지 않습니다.", HttpStatus.BAD_REQUEST),
    METHOD_NOT_ALLOWED("COMMON_003", "지원하지 않는 요청 방식입니다.", HttpStatus.METHOD_NOT_ALLOWED),
    RESOURCE_NOT_FOUND("COMMON_004", "요청한 리소스를 찾을 수 없습니다.", HttpStatus.NOT_FOUND),
    INTERNAL_ERROR("COMMON_999", "서버 내부 오류가 발생했습니다.", HttpStatus.INTERNAL_SERVER_ERROR),

    // AUTH
    LOGIN_FAILED("AUTH_001", "아이디 또는 비밀번호가 올바르지 않습니다.", HttpStatus.UNAUTHORIZED),
    AUTHENTICATION_REQUIRED("AUTH_002", "인증이 필요합니다.", HttpStatus.UNAUTHORIZED),
    ACCESS_DENIED("AUTH_003", "접근 권한이 없습니다.", HttpStatus.FORBIDDEN),
    INVALID_REFRESH_TOKEN("AUTH_004", "로그인 세션이 만료되었습니다. 다시 로그인해주세요.", HttpStatus.UNAUTHORIZED),

    // BLOCK
    BLOCK_NOT_FOUND("BLOCK_001", "요청한 블록을 찾을 수 없습니다.", HttpStatus.NOT_FOUND),

    // COMMENT
    COMMENT_NOT_FOUND("COMMENT_001", "요청한 댓글을 찾을 수 없습니다.", HttpStatus.NOT_FOUND),

    // POSITIONING MAP
    POSITIONING_MAP_NOT_FOUND("POSITIONING_MAP_001", "요청한 포지셔닝 맵을 찾을 수 없습니다.", HttpStatus.NOT_FOUND),
    POSITIONING_MAP_INVALID_SELECTION("POSITIONING_MAP_002", "포지셔닝 맵에 담을 블록 선택이 올바르지 않습니다.", HttpStatus.BAD_REQUEST),
    POSITIONING_MAP_COORDINATE_UNAVAILABLE("POSITIONING_MAP_003", "좌표를 산출할 수 없는 블록이 포함되어 있습니다.", HttpStatus.BAD_REQUEST),
    ;

    private final String code;
    private final String message;
    private final HttpStatus status;

    ErrorCode(String code, String message, HttpStatus status) {
        this.code = code;
        this.message = message;
        this.status = status;
    }

    public String code() {
        return code;
    }

    public String message() {
        return message;
    }

    public HttpStatus status() {
        return status;
    }
}
