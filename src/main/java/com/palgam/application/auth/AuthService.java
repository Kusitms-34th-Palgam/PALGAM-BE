package com.palgam.application.auth;

import com.palgam.api.auth.dto.LoginRequest;
import com.palgam.api.auth.dto.LoginResponse;
import com.palgam.api.auth.dto.RefreshRequest;
import com.palgam.api.auth.dto.RefreshResponse;
import com.palgam.api.auth.dto.UserSummary;
import com.palgam.domain.user.RefreshToken;
import com.palgam.domain.user.RefreshTokenRepository;
import com.palgam.domain.user.User;
import com.palgam.domain.user.UserRepository;
import com.palgam.global.error.BusinessException;
import com.palgam.global.error.ErrorCode;
import com.palgam.global.security.JwtProperties;
import com.palgam.global.security.JwtProvider;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 로그인/refresh/로그아웃 유스케이스. accessToken은 JWT, refreshToken은 서버가 발급하는
 * opaque 값이다 — DB에는 원문이 아니라 SHA-256 해시만 저장한다 (docs/decisions/004).
 */
@Service
public class AuthService {

    private static final int REFRESH_TOKEN_BYTES = 32;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtProvider jwtProvider;
    private final JwtProperties jwtProperties;

    public AuthService(UserRepository userRepository,
                        RefreshTokenRepository refreshTokenRepository,
                        PasswordEncoder passwordEncoder,
                        JwtProvider jwtProvider,
                        JwtProperties jwtProperties) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtProvider = jwtProvider;
        this.jwtProperties = jwtProperties;
    }

    @Transactional
    public LoginResponse login(LoginRequest request) {
        User user = userRepository.findByLgUserId(request.lgUserId())
                .orElseThrow(() -> new BusinessException(ErrorCode.LOGIN_FAILED));
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.LOGIN_FAILED);
        }

        String accessToken = jwtProvider.createAccessToken(user.getId());
        String refreshToken = generateOpaqueToken();
        Duration refreshTokenExpiry = request.autoLogin()
                ? jwtProperties.refreshTokenExpiryAutoLogin()
                : jwtProperties.refreshTokenExpiryDefault();
        refreshTokenRepository.save(new RefreshToken(
                user.getId(), hash(refreshToken), Instant.now().plus(refreshTokenExpiry)));

        return new LoginResponse(accessToken, refreshToken, UserSummary.from(user));
    }

    @Transactional
    public RefreshResponse refresh(RefreshRequest request) {
        RefreshToken refreshToken = refreshTokenRepository.findByTokenHash(hash(request.refreshToken()))
                .filter(token -> token.isValid(Instant.now()))
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN));

        return new RefreshResponse(jwtProvider.createAccessToken(refreshToken.getUserId()));
    }

    /** 해당 사용자의 모든 활성 세션을 로그아웃 처리한다 (docs/specs/auth-login.md). */
    @Transactional
    public void logout(Long userId) {
        Instant now = Instant.now();
        List<RefreshToken> activeTokens = refreshTokenRepository.findAllByUserIdAndRevokedAtIsNull(userId);
        activeTokens.forEach(token -> token.revoke(now));
    }

    private String generateOpaqueToken() {
        byte[] bytes = new byte[REFRESH_TOKEN_BYTES];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hash(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return Base64.getEncoder().encodeToString(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is a JDK-guaranteed algorithm", e);
        }
    }
}
