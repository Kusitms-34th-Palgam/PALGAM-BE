package com.palgam.global.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.palgam.global.common.ApiResponse;
import com.palgam.global.error.ErrorCode;
import com.palgam.global.logging.LoggingUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

/**
 * 인증은 됐지만 권한이 없는 요청에 403을 {@link ApiResponse} 형식으로 내려준다.
 */
@Component
public class JwtAccessDeniedHandler implements AccessDeniedHandler {

    private static final Logger log = LoggerFactory.getLogger(JwtAccessDeniedHandler.class);

    // Spring이 자동 구성하는 ObjectMapper 빈에 기대지 않는다 — build.gradle.kts 주석 참고
    // (webmvc starter가 Jackson 자동 구성을 전이로 끌고 오지 않는다). 직렬화할 응답이
    // 단순 record라 커스텀 설정 없는 기본 ObjectMapper로 충분하다.
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                        AccessDeniedException accessDeniedException) throws IOException {
        LoggingUtil.logBusinessError(log, accessDeniedException);
        ErrorCode errorCode = ErrorCode.ACCESS_DENIED;
        response.setStatus(errorCode.status().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(
                objectMapper.writeValueAsString(ApiResponse.fail(errorCode.code(), errorCode.message())));
    }
}
