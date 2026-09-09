package com.palgam.api;

import com.palgam.global.common.ApiResponse;
import com.palgam.global.error.BusinessException;
import com.palgam.global.error.ErrorCode;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 응답 형식과 예외 처리 동작 검증용 임시 컨트롤러.
 * 실제 기능 구현이 시작되면 제거한다.
 */
@RestController
@RequestMapping("/api/test")
public class TestController {

    @GetMapping
    public ApiResponse<String> test() {
        return ApiResponse.ok("ok");
    }

    @GetMapping("/business-error")
    public ApiResponse<Void> businessError() {
        throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND);
    }

    @GetMapping("/unexpected-error")
    public ApiResponse<Void> unexpectedError() {
        throw new IllegalStateException("의도적으로 발생시킨 예외");
    }

    @GetMapping("/param")
    public ApiResponse<Integer> param(@RequestParam int value) {
        return ApiResponse.ok(value);
    }
}
