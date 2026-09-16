package com.palgam.api.category;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.palgam.TestcontainersConfiguration;
import com.palgam.domain.common.BusinessDivision;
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
class CategoryControllerIntegrationTest {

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
    @DisplayName("유효한 accessToken으로 요청하면 BusinessDivision enum 정의 순서 그대로 반환한다")
    void returnsBusinessDivisionsInDeclarationOrder() throws Exception {
        User user = userRepository.save(new User(
                "category-test-" + System.nanoTime(), "테스트 사용자", null, null,
                passwordEncoder.encode("password")));
        String accessToken = jwtProvider.createAccessToken(user.getId());

        mockMvc.perform(get("/api/categories").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.length()").value(BusinessDivision.values().length))
                .andExpect(jsonPath("$.data[0]").value("LIVING_SOLUTION"))
                .andExpect(jsonPath("$.data[1]").value("KITCHEN_SOLUTION"))
                .andExpect(jsonPath("$.data[2]").value("BUILTIN_COOKING"))
                .andExpect(jsonPath("$.data[3]").value("COMPONENT_SOLUTION"));
    }

    @Test
    @DisplayName("토큰 없이 요청하면 401을 반환한다")
    void rejectsRequestWithoutToken() throws Exception {
        mockMvc.perform(get("/api/categories"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("AUTH_002"));
    }
}
