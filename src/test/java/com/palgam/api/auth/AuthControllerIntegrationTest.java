package com.palgam.api.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.palgam.TestcontainersConfiguration;
import com.palgam.api.auth.dto.LoginResponse;
import com.palgam.domain.user.RefreshTokenRepository;
import com.palgam.domain.user.User;
import com.palgam.domain.common.BusinessDivision;
import com.palgam.domain.user.UserRepository;
import com.palgam.global.common.ApiResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AuthControllerIntegrationTest {

    private static final String RAW_PASSWORD = "correct-horse-battery-staple";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private User seededUser;

    @BeforeEach
    void seedUser() {
        seededUser = userRepository.save(new User(
                "auth-test-" + System.nanoTime(), "테스트 사용자", null, BusinessDivision.LIVING_SOLUTION,
                passwordEncoder.encode(RAW_PASSWORD)));
    }

    @Test
    @Transactional
    @DisplayName("올바른 lgUserId/password로 로그인하면 accessToken/refreshToken과 사용자 정보를 받는다")
    void loginSucceedsWithValidCredentials() throws Exception {
        String responseBody = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(seededUser.getLgUserId(), RAW_PASSWORD, false)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.data.user.id").value(seededUser.getId()))
                .andExpect(jsonPath("$.data.user.lgUserId").value(seededUser.getLgUserId()))
                .andReturn().getResponse().getContentAsString();

        LoginResponse login = readLoginResponse(responseBody);
        assertThat(refreshTokenRepository.findByTokenHash(sha256(login.refreshToken()))).isPresent();
    }

    @Test
    @Transactional
    @DisplayName("비밀번호가 틀리면 401과 AUTH_001을 반환한다")
    void loginFailsWithWrongPassword() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(seededUser.getLgUserId(), "wrong-password", false)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("AUTH_001"));
    }

    @Test
    @Transactional
    @DisplayName("존재하지 않는 lgUserId도 비밀번호 불일치와 동일한 AUTH_001을 반환한다")
    void loginFailsWithUnknownUser() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("no-such-user", RAW_PASSWORD, false)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("AUTH_001"));
    }

    @Test
    @Transactional
    @DisplayName("유효한 refreshToken으로 refresh하면 새 accessToken을 받는다")
    void refreshSucceedsWithValidToken() throws Exception {
        LoginResponse login = login(false);

        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + login.refreshToken() + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty());
    }

    @Test
    @Transactional
    @DisplayName("존재하지 않는 refreshToken은 401과 AUTH_004를 반환한다")
    void refreshFailsWithUnknownToken() throws Exception {
        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"not-a-real-token\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("AUTH_004"));
    }

    @Test
    @Transactional
    @DisplayName("인증 없이 로그아웃을 호출하면 401을 반환한다")
    void logoutRequiresAuthentication() throws Exception {
        mockMvc.perform(post("/api/auth/logout").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("AUTH_002"));
    }

    @Test
    @Transactional
    @DisplayName("로그아웃하면 refreshToken이 revoke되어 이후 refresh가 거부된다")
    void logoutRevokesRefreshToken() throws Exception {
        LoginResponse login = login(false);

        mockMvc.perform(post("/api/auth/logout")
                        .header("Authorization", "Bearer " + login.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + login.refreshToken() + "\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("AUTH_004"));
    }

    private LoginResponse login(boolean autoLogin) throws Exception {
        String responseBody = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(seededUser.getLgUserId(), RAW_PASSWORD, autoLogin)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return readLoginResponse(responseBody);
    }

    private LoginResponse readLoginResponse(String responseBody) throws Exception {
        ApiResponse<LoginResponse> response = objectMapper.readValue(
                responseBody, new TypeReference<ApiResponse<LoginResponse>>() {
                });
        return response.data();
    }

    private String loginBody(String lgUserId, String password, boolean autoLogin) {
        return """
                {"lgUserId":"%s","password":"%s","autoLogin":%s}
                """.formatted(lgUserId, password, autoLogin);
    }

    private String sha256(String value) throws Exception {
        var digest = java.security.MessageDigest.getInstance("SHA-256");
        return java.util.Base64.getEncoder().encodeToString(
                digest.digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }
}
