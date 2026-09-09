package com.palgam.global.error;

import com.palgam.global.common.ApiResponse;
import com.palgam.global.logging.LoggingUtil;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * 모든 예외를 {@link ApiResponse} 실패 형식으로 변환한다.
 *
 * <p>로그 수준 원칙:
 * <ul>
 *   <li>의도된 실패(잘못된 입력, 비즈니스 규칙 위반) → WARN, 스택트레이스 없음</li>
 *   <li>예상하지 못한 실패 → ERROR + 스택트레이스, 응답에는 eventId만 노출</li>
 * </ul>
 *
 * <p>내부 예외 메시지를 응답에 그대로 싣지 않는다. 쿼리·경로·라이브러리 내부 정보가 새어나간다.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** 개발자가 명시적으로 던진 예외. */
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiResponse<Void>> handleBusiness(BusinessException e) {
        LoggingUtil.logBusinessError(log, e);
        ErrorCode errorCode = e.errorCode();
        return ResponseEntity.status(errorCode.status())
                .body(ApiResponse.fail(errorCode.code(), e.getMessage(), e.detail()));
    }

    /** {@code @Valid} 검증 실패. @RequestBody / @ModelAttribute 모두 BindException 하위다. */
    @ExceptionHandler(BindException.class)
    public ResponseEntity<ApiResponse<Void>> handleBind(BindException e) {
        LoggingUtil.logBusinessError(log, e);
        FieldError fieldError = e.getBindingResult().getFieldErrors().stream().findFirst().orElse(null);
        Map<String, Object> detail = null;
        if (fieldError != null) {
            detail = detail(fieldError.getField(),
                    fieldError.getDefaultMessage() != null ? fieldError.getDefaultMessage() : "올바르지 않은 값입니다.");
        }
        return badRequest(ErrorCode.INVALID_INPUT, detail);
    }

    /** {@code @Validated} 파라미터 검증 실패. */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiResponse<Void>> handleConstraintViolation(ConstraintViolationException e) {
        LoggingUtil.logBusinessError(log, e);
        ConstraintViolation<?> violation = e.getConstraintViolations().stream().findFirst().orElse(null);
        Map<String, Object> detail = null;
        if (violation != null) {
            String path = violation.getPropertyPath().toString();
            String field = path.substring(path.lastIndexOf('.') + 1);
            detail = detail(field, violation.getMessage());
        }
        return badRequest(ErrorCode.INVALID_INPUT, detail);
    }

    /** 쿼리 파라미터 / 경로 변수 타입 변환 실패. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiResponse<Void>> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        LoggingUtil.logBusinessError(log, e);
        return badRequest(ErrorCode.INVALID_INPUT, detail(e.getName(), "올바르지 않은 값입니다."));
    }

    /** 필수 파라미터 누락. */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiResponse<Void>> handleMissingParameter(MissingServletRequestParameterException e) {
        LoggingUtil.logBusinessError(log, e);
        return badRequest(ErrorCode.INVALID_INPUT, detail(e.getParameterName(), "필수 파라미터가 없습니다."));
    }

    /** 요청 본문 파싱 실패. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Void>> handleNotReadable(HttpMessageNotReadableException e) {
        String eventId = LoggingUtil.logBusinessError(log, e);
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("eventId", eventId);
        return badRequest(ErrorCode.INVALID_JSON, detail);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiResponse<Void>> handleMethodNotSupported(HttpRequestMethodNotSupportedException e) {
        LoggingUtil.logBusinessError(log, e);
        return status(ErrorCode.METHOD_NOT_ALLOWED, null);
    }

    /** 매핑되지 않은 경로. 존재하지 않는 URL 요청은 서버 오류가 아니다. */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleNoResource(NoResourceFoundException e) {
        return status(ErrorCode.RESOURCE_NOT_FOUND, null);
    }

    /** 위에서 처리하지 못한 모든 예외. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleException(Exception e) {
        String eventId = LoggingUtil.logUnexpectedError(log, e);
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("eventId", eventId);
        return status(ErrorCode.INTERNAL_ERROR, detail);
    }

    private Map<String, Object> detail(String field, String reason) {
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("field", field);
        detail.put("reason", reason);
        return detail;
    }

    private ResponseEntity<ApiResponse<Void>> badRequest(ErrorCode errorCode, Object detail) {
        return status(errorCode, detail);
    }

    private ResponseEntity<ApiResponse<Void>> status(ErrorCode errorCode, Object detail) {
        return ResponseEntity.status(errorCode.status())
                .body(ApiResponse.fail(errorCode.code(), errorCode.message(), detail));
    }
}
