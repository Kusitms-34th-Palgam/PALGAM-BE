package com.palgam.global.error;

/**
 * 개발자가 의도적으로 던지는 예외.
 * 클라이언트에게 알려줘야 하는 "정상적인 실패"이므로 스택트레이스 없이 WARN으로만 남긴다.
 */
public class BusinessException extends ApplicationException {

    private final ErrorCode errorCode;
    private final transient Object detail;

    public BusinessException(ErrorCode errorCode) {
        this(errorCode, null, null);
    }

    public BusinessException(ErrorCode errorCode, Object detail) {
        this(errorCode, detail, null);
    }

    public BusinessException(ErrorCode errorCode, Object detail, String customMessage) {
        super(customMessage != null ? customMessage : errorCode.message());
        this.errorCode = errorCode;
        this.detail = detail;
    }

    public ErrorCode errorCode() {
        return errorCode;
    }

    public Object detail() {
        return detail;
    }
}
