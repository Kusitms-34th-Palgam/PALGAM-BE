package com.palgam.global.logging;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * 요청 하나마다 traceId / eventId / clientIp / memberId를 MDC에 넣고 시작·종료를 기록한다.
 *
 * <p>memberId는 SecurityContextHolder에서 꺼낸다. Spring Security의 인증 필터체인
 * (JwtAuthenticationFilter 포함)은 이 필터보다 먼저 실행되므로 이 시점엔 인증이 이미
 * 끝나 있다 — FilterOrderIntegrationTest에서 실제 요청으로 검증했다.
 */
@Component
public class MdcLoggingFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(MdcLoggingFilter.class);

    private static final List<String> CLIENT_IP_HEADERS = List.of(
            "X-Forwarded-For",
            "X-Real-IP"
    );

    private static final String GUEST_MEMBER_ID = "guest";

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return !path.startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        long startedAt = System.currentTimeMillis();
        String clientIp = clientIp(request);
        String memberId = currentMemberId();
        Throwable thrown = null;

        MDC.put(LoggingUtil.TRACE_ID, UUID.randomUUID().toString());
        MDC.put(LoggingUtil.EVENT_ID, LoggingUtil.generateEventId());
        MDC.put(LoggingUtil.CLIENT_IP, clientIp);
        MDC.put(LoggingUtil.MEMBER_ID, memberId);

        try {
            log.info("[REQ START] method={} path={} client={} member={}",
                    request.getMethod(), request.getRequestURI(), clientIp, memberId);
            chain.doFilter(request, response);
        } catch (Exception | Error ex) {
            thrown = ex;
            throw ex;
        } finally {
            long durationMs = System.currentTimeMillis() - startedAt;
            // 예외가 필터 밖으로 던져지면 응답 상태가 아직 200일 수 있다.
            int status = (thrown != null && response.getStatus() < 400)
                    ? HttpServletResponse.SC_INTERNAL_SERVER_ERROR
                    : response.getStatus();

            String message = "[REQ END] method={} path={} status={} durationMs={} client={} member={}";
            Object[] args = {request.getMethod(), request.getRequestURI(), status, durationMs, clientIp, memberId};

            if (status >= 500) {
                log.error(message, args);
            } else if (status >= 400) {
                log.warn(message, args);
            } else {
                log.info(message, args);
            }

            for (String key : LoggingUtil.MDC_KEYS) {
                MDC.remove(key);
            }
        }
    }

    /** 인증되지 않은 요청(비회원, permitAll 경로 포함)은 guest로 구분한다. */
    private String currentMemberId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || authentication instanceof AnonymousAuthenticationToken) {
            return GUEST_MEMBER_ID;
        }
        return String.valueOf(authentication.getPrincipal());
    }

    /**
     * 프록시가 신뢰 가능한 사설/루프백 주소일 때만 전달 헤더를 사용한다.
     * 그렇지 않으면 클라이언트가 헤더를 위조해 로그의 IP를 마음대로 바꿀 수 있다.
     */
    private String clientIp(HttpServletRequest request) {
        String remoteAddr = request.getRemoteAddr();
        if (!isTrustedProxy(remoteAddr)) {
            return remoteAddr;
        }
        for (String header : CLIENT_IP_HEADERS) {
            String value = firstHeaderValue(request.getHeader(header));
            if (value != null && parseIpLiteral(value) != null) {
                return value;
            }
        }
        return remoteAddr;
    }

    private String firstHeaderValue(String header) {
        if (header == null || header.isBlank()) {
            return null;
        }
        String first = header.split(",")[0].trim();
        if (first.isEmpty() || first.equalsIgnoreCase("unknown")) {
            return null;
        }
        return first;
    }

    private boolean isTrustedProxy(String remoteAddr) {
        InetAddress address = parseIpLiteral(remoteAddr);
        if (address == null) {
            return false;
        }
        return address.isLoopbackAddress()
                || address.isSiteLocalAddress()
                || address.isLinkLocalAddress()
                || isUniqueLocal(address);
    }

    /** IPv6 unique local address (fc00::/7). */
    private boolean isUniqueLocal(InetAddress address) {
        byte[] bytes = address.getAddress();
        return bytes.length == 16 && (bytes[0] & 0xFE) == 0xFC;
    }

    /**
     * 리터럴 IP만 허용한다. {@code InetAddress.getByName}에 호스트명이 들어가면
     * 요청 처리 중에 DNS 조회가 발생한다.
     */
    private InetAddress parseIpLiteral(String value) {
        if (value == null) {
            return null;
        }
        String candidate = value.trim();
        if (candidate.startsWith("[") && candidate.endsWith("]")) {
            candidate = candidate.substring(1, candidate.length() - 1);
        }
        if (candidate.isBlank()) {
            return null;
        }
        if (candidate.indexOf(':') < 0 && !candidate.matches("^[0-9.]+$")) {
            return null;
        }
        if (candidate.indexOf(':') >= 0 && !candidate.matches("^[0-9A-Fa-f:.%]+$")) {
            return null;
        }
        try {
            return InetAddress.getByName(candidate);
        } catch (UnknownHostException e) {
            return null;
        }
    }
}
