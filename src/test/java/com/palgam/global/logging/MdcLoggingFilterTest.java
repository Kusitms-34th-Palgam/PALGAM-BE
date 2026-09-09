package com.palgam.global.logging;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.FilterChain;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class MdcLoggingFilterTest {

    private final MdcLoggingFilter filter = new MdcLoggingFilter();

    private Map<String, String> captureMdcDuring(MockHttpServletRequest request) throws Exception {
        Map<String, String> captured = new HashMap<>();
        FilterChain chain = (req, res) -> {
            for (String key : LoggingUtil.MDC_KEYS) {
                captured.put(key, MDC.get(key));
            }
        };
        filter.doFilter(request, new MockHttpServletResponse(), chain);
        return captured;
    }

    @Test
    @DisplayName("요청 처리 중에는 MDC 키가 채워지고 종료 후에는 모두 제거된다")
    void populatesAndClearsMdc() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/test");
        request.setRemoteAddr("203.0.113.10");

        Map<String, String> captured = captureMdcDuring(request);

        assertThat(captured.get(LoggingUtil.TRACE_ID)).isNotBlank();
        assertThat(captured.get(LoggingUtil.EVENT_ID)).hasSize(8);
        assertThat(captured.get(LoggingUtil.CLIENT_IP)).isEqualTo("203.0.113.10");

        for (String key : LoggingUtil.MDC_KEYS) {
            assertThat(MDC.get(key)).isNull();
        }
    }

    @Test
    @DisplayName("체인에서 예외가 나도 MDC 를 정리한다")
    void clearsMdcOnException() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/test");
        request.setRemoteAddr("127.0.0.1");
        FilterChain chain = (req, res) -> {
            throw new IllegalStateException("boom");
        };

        try {
            filter.doFilter(request, new MockHttpServletResponse(), chain);
        } catch (Exception ignored) {
            // 예외는 그대로 전파되어야 한다. 여기서는 MDC 정리만 확인한다.
        }

        for (String key : LoggingUtil.MDC_KEYS) {
            assertThat(MDC.get(key)).isNull();
        }
    }

    @Test
    @DisplayName("신뢰할 수 없는 원격 주소의 X-Forwarded-For 는 무시한다")
    void ignoresForwardedHeaderFromUntrustedRemote() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/test");
        request.setRemoteAddr("203.0.113.10");
        request.addHeader("X-Forwarded-For", "1.2.3.4");

        Map<String, String> captured = captureMdcDuring(request);

        assertThat(captured.get(LoggingUtil.CLIENT_IP)).isEqualTo("203.0.113.10");
    }

    @Test
    @DisplayName("신뢰 가능한 프록시의 X-Forwarded-For 첫 값을 클라이언트 IP 로 쓴다")
    void usesForwardedHeaderFromTrustedProxy() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/test");
        request.setRemoteAddr("10.0.0.1");
        request.addHeader("X-Forwarded-For", "1.2.3.4, 10.0.0.1");

        Map<String, String> captured = captureMdcDuring(request);

        assertThat(captured.get(LoggingUtil.CLIENT_IP)).isEqualTo("1.2.3.4");
    }

    @Test
    @DisplayName("IP 리터럴이 아닌 전달 헤더 값은 사용하지 않는다")
    void ignoresNonIpForwardedValue() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/test");
        request.setRemoteAddr("10.0.0.1");
        request.addHeader("X-Forwarded-For", "evil.example.com");

        Map<String, String> captured = captureMdcDuring(request);

        assertThat(captured.get(LoggingUtil.CLIENT_IP)).isEqualTo("10.0.0.1");
    }

    @Test
    @DisplayName("/api 로 시작하지 않는 경로는 필터를 타지 않는다")
    void skipsNonApiPath() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/actuator/health");
        request.setRemoteAddr("127.0.0.1");

        Map<String, String> captured = captureMdcDuring(request);

        assertThat(captured.get(LoggingUtil.TRACE_ID)).isNull();
    }
}
