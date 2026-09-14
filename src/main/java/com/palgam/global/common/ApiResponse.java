package com.palgam.global.common;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * 모든 API 응답의 고정 형식.
 *
 * <pre>
 * 성공: { "success": true,  "data": { ... } }
 * 실패: { "success": false, "error": { "code": ..., "message": ..., "detail": ... } }
 * </pre>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiResponse<T>(
        boolean success,
        T data,
        ApiError error
) {

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(true, data, null);
    }

    public static ApiResponse<Void> ok() {
        return new ApiResponse<>(true, null, null);
    }

    public static ApiResponse<Void> fail(String code, String message, Object detail) {
        return new ApiResponse<>(false, null, new ApiError(code, message, detail));
    }

    public static ApiResponse<Void> fail(String code, String message) {
        return fail(code, message, null);
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ApiError(
            String code,
            String message,
            Object detail
    ) {
    }
}
