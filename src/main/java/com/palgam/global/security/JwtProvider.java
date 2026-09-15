package com.palgam.global.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Component;

/**
 * accessToken(JWT)의 발급과 검증만 담당한다.
 *
 * <p>refreshToken은 JWT가 아니라 서버가 DB에 저장·조회하는 불투명(opaque) 값이다
 * (docs/decisions/004-jwt-authentication.md). 생성은 {@code application/auth}에서 한다.
 */
@Component
public class JwtProvider {

    private static final int MIN_SECRET_BYTES = 32;

    private final SecretKey key;
    private final java.time.Duration accessTokenExpiry;

    public JwtProvider(JwtProperties properties) {
        byte[] secretBytes = properties.secret().getBytes(StandardCharsets.UTF_8);
        if (secretBytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "jwt.secret must be at least " + MIN_SECRET_BYTES + " bytes for HS256, was " + secretBytes.length);
        }
        this.key = Keys.hmacShaKeyFor(secretBytes);
        this.accessTokenExpiry = properties.accessTokenExpiry();
    }

    public String createAccessToken(Long userId) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(accessTokenExpiry)))
                .signWith(key)
                .compact();
    }

    /** 서명·만료 검증에 성공하면 subject(userId)를 반환한다. 실패하면 빈 값. */
    public Optional<Long> validateAndGetUserId(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            return Optional.of(Long.valueOf(claims.getSubject()));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
