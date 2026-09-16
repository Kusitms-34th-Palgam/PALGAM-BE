package com.palgam.api.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.palgam.TestcontainersConfiguration;
import com.palgam.domain.common.BusinessDivision;
import com.palgam.domain.user.User;
import com.palgam.domain.user.UserRepository;
import com.palgam.global.security.JwtProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class UserControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtProvider jwtProvider;

    private User seededUser;

    @BeforeEach
    void seedUser() {
        seededUser = userRepository.save(new User(
                "user-me-test-" + System.nanoTime(), "테스트 사용자", "test@example.com", BusinessDivision.LIVING_SOLUTION,
                passwordEncoder.encode("password")));
    }

    @Test
    @Transactional
    @DisplayName("유효한 accessToken으로 요청하면 본인 정보를 반환한다")
    void returnsOwnInfoWithValidToken() throws Exception {
        String accessToken = jwtProvider.createAccessToken(seededUser.getId());

        mockMvc.perform(get("/api/users/me").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(seededUser.getId()))
                .andExpect(jsonPath("$.data.lgUserId").value(seededUser.getLgUserId()))
                .andExpect(jsonPath("$.data.name").value("테스트 사용자"))
                .andExpect(jsonPath("$.data.email").value("test@example.com"))
                .andExpect(jsonPath("$.data.businessDivision").value("LIVING_SOLUTION"));
    }

    @Test
    @Transactional
    @DisplayName("토큰 없이 요청하면 401을 반환한다")
    void rejectsRequestWithoutToken() throws Exception {
        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("AUTH_002"));
    }

    @Test
    @Transactional
    @DisplayName("accessToken은 유효하나 유저가 없으면 404를 반환한다")
    void returnsNotFoundWhenUserDeleted() throws Exception {
        String accessToken = jwtProvider.createAccessToken(seededUser.getId());
        userRepository.deleteById(seededUser.getId());

        mockMvc.perform(get("/api/users/me").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("COMMON_004"));
    }

    @Test
    @Transactional
    @DisplayName("유효한 accessToken으로 소속 사업부를 변경하면 변경된 값을 반환한다")
    void updatesDepartmentWithValidToken() throws Exception {
        String accessToken = jwtProvider.createAccessToken(seededUser.getId());

        mockMvc.perform(patch("/api/users/me/department")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"businessDivision\":\"LIVING_SOLUTION\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.businessDivision").value("LIVING_SOLUTION"));

        User reloaded = userRepository.findById(seededUser.getId()).orElseThrow();
        assertThat(reloaded.getBusinessDivision()).isEqualTo(BusinessDivision.LIVING_SOLUTION);
    }

    @Test
    @Transactional
    @DisplayName("토큰 없이 소속 사업부 변경을 요청하면 401을 반환한다")
    void rejectsDepartmentUpdateWithoutToken() throws Exception {
        mockMvc.perform(patch("/api/users/me/department")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"businessDivision\":\"LIVING_SOLUTION\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("AUTH_002"));
    }

    @Test
    @Transactional
    @DisplayName("businessDivision이 정의된 코드가 아니면 400을 반환한다")
    void rejectsUnknownDepartment() throws Exception {
        String accessToken = jwtProvider.createAccessToken(seededUser.getId());

        mockMvc.perform(patch("/api/users/me/department")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"businessDivision\":\"NOT_A_DIVISION\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("COMMON_002"));
    }

    @Test
    @Transactional
    @DisplayName("businessDivision이 없으면 400을 반환한다")
    void rejectsMissingDepartment() throws Exception {
        String accessToken = jwtProvider.createAccessToken(seededUser.getId());

        mockMvc.perform(patch("/api/users/me/department")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("COMMON_001"));
    }
}
