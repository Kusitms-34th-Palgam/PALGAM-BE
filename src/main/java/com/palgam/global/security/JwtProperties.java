package com.palgam.global.security;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * {@code jwt.*} 설정. accessToken 서명 키와 각 토큰의 만료 기간을 담는다.
 *
 * <p>{@code refreshTokenExpiryDefault}/{@code refreshTokenExpiryAutoLogin}은
 * 로그인 요청의 {@code autoLogin} 값에 따라 골라 쓴다 (docs/specs/auth-login.md 참고).
 */
@ConfigurationProperties(prefix = "jwt")
public record JwtProperties(
        String secret,
        Duration accessTokenExpiry,
        Duration refreshTokenExpiryDefault,
        Duration refreshTokenExpiryAutoLogin
) {
}
