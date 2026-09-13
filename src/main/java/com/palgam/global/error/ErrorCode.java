package com.palgam.global.error;

import org.springframework.http.HttpStatus;

/**
 * 에러 코드는 {@code DOMAIN_NNN} 형식으로 고정한다.
 * 한번 부여한 코드 문자열은 클라이언트 계약이므로 재사용하거나 의미를 바꾸지 않는다.
 *
 * <p>수집 소스의 실패는 여기서 예외로 던지지 않는다.
 * 한 소스의 실패가 전체 수집 실행을 중단시키면 안 되므로 수집 상태로 기록한다.
 * (docs/GROUND_RULES.md 3절)
 */
public enum ErrorCode {

    // COMMON
    INVALID_INPUT("COMMON_001", "잘못된 입력입니다.", HttpStatus.BAD_REQUEST),
    INVALID_JSON("COMMON_002", "요청 본문 형식이 올바르지 않습니다.", HttpStatus.BAD_REQUEST),
    METHOD_NOT_ALLOWED("COMMON_003", "지원하지 않는 요청 방식입니다.", HttpStatus.METHOD_NOT_ALLOWED),
    RESOURCE_NOT_FOUND("COMMON_004", "요청한 리소스를 찾을 수 없습니다.", HttpStatus.NOT_FOUND),
    INTERNAL_ERROR("COMMON_999", "서버 내부 오류가 발생했습니다.", HttpStatus.INTERNAL_SERVER_ERROR),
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
