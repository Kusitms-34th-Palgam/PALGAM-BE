package com.palgam.domain.user;

import lombok.*;

import jakarta.persistence.*;
import com.palgam.domain.common.BaseEntity;
import java.time.Instant;

/**
 * 로그인 시 발급된 refreshToken의 서버 측 기록.
 *
 * <p>토큰 원문은 저장하지 않고 해시만 저장한다. {@code revokedAt}이 있으면
 * 로그아웃 등으로 무효화된 토큰이며, {@code /api/auth/refresh}가 거부한다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "refresh_tokens")
public class RefreshToken extends BaseEntity {

    @jakarta.persistence.Id
    @jakarta.persistence.GeneratedValue(strategy = jakarta.persistence.GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "token_hash", length = 255, nullable = false, unique = true)
    private String tokenHash;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    public RefreshToken(Long userId, String tokenHash, Instant expiresAt) {
        this.userId = userId;
        this.tokenHash = tokenHash;
        this.expiresAt = expiresAt;
    }

    public boolean isValid(Instant now) {
        return revokedAt == null && expiresAt.isAfter(now);
    }

    public void revoke(Instant now) {
        this.revokedAt = now;
    }
}
