package com.palgam.global.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * {@code Authorization: Bearer <accessToken>}을 검증해 인증된 사용자를 SecurityContext에 채운다.
 *
 * <p>토큰이 없거나 유효하지 않아도 여기서 요청을 막지 않는다 — 그대로 다음 필터로 넘기고,
 * 인증이 필요한 요청인지는 {@code SecurityConfig}의 {@code authorizeHttpRequests}가 판단한다.
 * 인증이 필요한데 없으면 {@link JwtAuthenticationEntryPoint}가 401로 응답한다.
 *
 * <p>{@code @Component}로 등록하지 않는다 — 일반 서블릿 필터로 중복 등록되는 걸 막고
 * {@code SecurityConfig}가 Spring Security 필터체인에만 명시적으로 끼워 넣는다. 이 체인은
 * {@code MdcLoggingFilter}(일반 빈, 기본 우선순위 낮음)보다 먼저 실행되므로, MDC에 memberId를
 * 채울 시점엔 인증이 이미 끝나 있다.
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String AUTHORIZATION_HEADER = "Authorization";
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtProvider jwtProvider;

    public JwtAuthenticationFilter(JwtProvider jwtProvider) {
        this.jwtProvider = jwtProvider;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        extractToken(request)
                .flatMap(jwtProvider::validateAndGetUserId)
                .ifPresent(this::authenticate);
        chain.doFilter(request, response);
    }

    private void authenticate(Long userId) {
        var authentication = new UsernamePasswordAuthenticationToken(
                userId, null, List.of(new SimpleGrantedAuthority("ROLE_USER")));
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    private Optional<String> extractToken(HttpServletRequest request) {
        String header = request.getHeader(AUTHORIZATION_HEADER);
        if (header != null && header.startsWith(BEARER_PREFIX)) {
            return Optional.of(header.substring(BEARER_PREFIX.length()));
        }
        return Optional.empty();
    }
}
