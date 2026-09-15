package com.palgam;

import static org.assertj.core.api.Assertions.assertThat;

import com.palgam.global.security.JwtProvider;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * MdcLoggingFilter는 {@code @Component}로만 등록돼 있어 Boot가 기본 우선순위(LOWEST_PRECEDENCE)로
 * 서블릿 필터체인에 끼워 넣는다. 이 테스트는 "Spring Security의 인증 필터가 그런 기본 우선순위
 * 필터보다 먼저 실행된다"는 가정을, 실제 내장 서버로 요청을 보내 SecurityContext가 채워진
 * 상태를 관찰함으로써 검증한다 — 문서나 순서값을 읽는 것이 아니라 실제 동작을 확인한다.
 *
 * <p>{@link AuthenticationCaptureFilter}는 MdcLoggingFilter와 동일하게 순서를 지정하지 않은
 * 평범한 {@code Filter} 빈으로 등록해, MdcLoggingFilter가 실행될 때와 같은 조건을 재현한다.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({TestcontainersConfiguration.class, FilterOrderIntegrationTest.ProbeConfig.class})
class FilterOrderIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private JwtProvider jwtProvider;

    @Autowired
    private AuthenticationCapture authenticationCapture;

    private RestTestClient client;

    @BeforeEach
    void setUp() {
        authenticationCapture.authentication = null;
        client = RestTestClient.bindToServer()
                .baseUrl("http://localhost:" + port)
                .build();
    }

    @Test
    @DisplayName("기본 우선순위 필터(MdcLoggingFilter와 동일 조건)가 실행되는 시점엔 JWT 인증이 이미 끝나 있다")
    void jwtAuthenticationRunsBeforeDefaultOrderFilters() {
        Long userId = 42L;
        String accessToken = jwtProvider.createAccessToken(userId);

        client.get().uri("/api/test")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .exchange()
                .expectStatus().isOk();

        Authentication captured = authenticationCapture.authentication;
        assertThat(captured).isNotNull();
        assertThat(captured.getPrincipal()).isEqualTo(userId);
    }

    @Test
    @DisplayName("토큰이 없으면 기본 우선순위 필터 시점에도 인증이 비어 있고, 요청은 401로 거부된다")
    void unauthenticatedRequestReachesFilterWithoutAuthentication() {
        client.get().uri("/api/test")
                .exchange()
                .expectStatus().isUnauthorized();

        assertThat(authenticationCapture.authentication).isNull();
    }

    static class AuthenticationCapture {
        volatile Authentication authentication;
    }

    /** MdcLoggingFilter와 동일하게 순서를 지정하지 않은 평범한 Filter 빈. */
    static class AuthenticationCaptureFilter extends OncePerRequestFilter {

        private final AuthenticationCapture capture;

        AuthenticationCaptureFilter(AuthenticationCapture capture) {
            this.capture = capture;
        }

        @Override
        protected void doFilterInternal(HttpServletRequest request,
                                        HttpServletResponse response,
                                        FilterChain chain) throws ServletException, IOException {
            capture.authentication = SecurityContextHolder.getContext().getAuthentication();
            chain.doFilter(request, response);
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class ProbeConfig {

        @Bean
        AuthenticationCapture authenticationCapture() {
            return new AuthenticationCapture();
        }

        @Bean
        AuthenticationCaptureFilter authenticationCaptureFilter(AuthenticationCapture capture) {
            return new AuthenticationCaptureFilter(capture);
        }
    }
}
