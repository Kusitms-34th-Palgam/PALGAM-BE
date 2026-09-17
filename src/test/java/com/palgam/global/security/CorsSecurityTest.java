package com.palgam.global.security;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.palgam.api.TestController;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(TestController.class)
@Import({SecurityConfig.class, JwtAuthenticationEntryPoint.class, JwtAccessDeniedHandler.class,
        CorsSecurityTest.SecurityTestConfiguration.class})
class CorsSecurityTest {

    @TestConfiguration(proxyBeanMethods = false)
    @EnableWebSecurity
    static class SecurityTestConfiguration {
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtProvider jwtProvider;

    @ParameterizedTest
    @ValueSource(strings = {"GET", "POST", "PUT", "PATCH", "DELETE", "HEAD", "OPTIONS"})
    void preflightAllowsAnyMethodAndHeadersWithoutAuthentication(String method) throws Exception {
        mockMvc.perform(options("/api/test")
                        .header("Origin", "https://arbitrary.example")
                        .header("Access-Control-Request-Method", method)
                        .header("Access-Control-Request-Headers", "Authorization, Content-Type, X-Custom"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "*"))
                .andExpect(header().string("Access-Control-Allow-Methods", method))
                .andExpect(header().string("Access-Control-Allow-Headers", "Authorization, Content-Type, X-Custom"))
                .andExpect(header().doesNotExist("Access-Control-Allow-Credentials"));
    }

    @Test
    void actualRequestStillRequiresAuthenticationAndIncludesCorsHeaders() throws Exception {
        mockMvc.perform(get("/api/test").header("Origin", "http://localhost:3000"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("Access-Control-Allow-Origin", "*"))
                .andExpect(jsonPath("$.error.code").value("AUTH_002"));
    }

    @Test
    void bearerAuthenticatedRequestSucceedsWithCorsHeaders() throws Exception {
        when(jwtProvider.validateAndGetUserId("valid-test-token")).thenReturn(Optional.of(42L));

        mockMvc.perform(get("/api/test")
                        .header("Authorization", "Bearer valid-test-token")
                        .header("Origin", "https://another.example"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "*"))
                .andExpect(jsonPath("$.data").value("ok"));

        verify(jwtProvider).validateAndGetUserId("valid-test-token");
    }

    @Test
    void invalidBearerTokenIsRejectedWithCorsHeaders() throws Exception {
        when(jwtProvider.validateAndGetUserId("invalid-test-token")).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/test")
                        .header("Authorization", "Bearer invalid-test-token")
                        .header("Origin", "https://another.example"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("Access-Control-Allow-Origin", "*"))
                .andExpect(jsonPath("$.error.code").value("AUTH_002"));

        verify(jwtProvider).validateAndGetUserId("invalid-test-token");
    }
}
