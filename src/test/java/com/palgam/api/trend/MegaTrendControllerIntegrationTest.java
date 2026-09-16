package com.palgam.api.trend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.palgam.TestcontainersConfiguration;
import com.palgam.api.trend.dto.MegaTrendResponse;
import com.palgam.domain.user.User;
import com.palgam.domain.user.UserRepository;
import com.palgam.global.common.ApiResponse;
import com.palgam.global.security.JwtProvider;
import java.util.List;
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

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    @Transactional
    @DisplayName("유효한 accessToken으로 요청하면 메가트렌드 8개를 id/name 매핑과 sortOrder 순서까지 정확히 반환한다")
    void returnsAllMegaTrendsInSortOrder() throws Exception {
        User user = userRepository.save(new User(
                "megatrend-test-" + System.nanoTime(), "테스트 사용자", null, null,
                passwordEncoder.encode("password")));
        String accessToken = jwtProvider.createAccessToken(user.getId());

        String responseBody = mockMvc.perform(get("/api/megatrend").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andReturn().getResponse().getContentAsString();

        List<MegaTrendResponse> megaTrends = objectMapper.readValue(
                        responseBody, new TypeReference<ApiResponse<List<MegaTrendResponse>>>() {
                        })
                .data();

        assertThat(megaTrends).extracting(MegaTrendResponse::name).containsExactly(
                "1인 가구", "펫", "건강·웰니스", "시니어·에이징", "소형 주거·공간 효율",
                "친환경·지속가능성", "스마트홈·자동화", "프리미엄 케어");
        assertThat(megaTrends).extracting(MegaTrendResponse::id).containsExactly(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L);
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
