package com.palgam.api.trend;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.palgam.TestcontainersConfiguration;
import com.palgam.domain.user.User;
import com.palgam.domain.user.UserRepository;
import com.palgam.global.security.JwtProvider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class MegaTrendControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtProvider jwtProvider;

    @Test
    @Transactional
    @DisplayName("유효한 accessToken으로 요청하면 메가트렌드 8개를 sortOrder 순서대로 반환한다")
    void returnsAllMegaTrendsInSortOrder() throws Exception {
        User user = userRepository.save(new User(
                "megatrend-test-" + System.nanoTime(), "테스트 사용자", null, null,
                passwordEncoder.encode("password")));
        String accessToken = jwtProvider.createAccessToken(user.getId());

        mockMvc.perform(get("/api/megatrend").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.length()").value(8))
                .andExpect(jsonPath("$.data[0].name").value("1인 가구"))
                .andExpect(jsonPath("$.data[1].name").value("펫"))
                .andExpect(jsonPath("$.data[7].name").value("프리미엄 케어"))
                .andExpect(jsonPath("$.data[0].id").isNumber());
    }

    @Test
    @DisplayName("토큰 없이 요청하면 401을 반환한다")
    void rejectsRequestWithoutToken() throws Exception {
        mockMvc.perform(get("/api/megatrend"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("AUTH_002"));
    }
}
