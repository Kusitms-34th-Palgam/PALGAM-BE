package com.palgam.global.error;

/**
 * 이 애플리케이션이 명시적으로 던지는 예외의 최상위 타입.
 */
public abstract class ApplicationException extends RuntimeException {

    protected ApplicationException(String message) {
        super(message);
    }

    protected ApplicationException(String message, Throwable cause) {
        super(message, cause);
    }
}
