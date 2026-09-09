package com.palgam.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.palgam.global.error.GlobalExceptionHandler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(TestController.class)
@Import(GlobalExceptionHandler.class)
class TestControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("성공 응답은 success=true 와 data 를 담고 error 를 내보내지 않는다")
    void successResponse() throws Exception {
        mockMvc.perform(get("/api/test"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").value("ok"))
                .andExpect(jsonPath("$.error").doesNotExist());
    }

    @Test
    @DisplayName("BusinessException 은 ErrorCode 의 상태와 코드로 변환된다")
    void businessException() throws Exception {
        mockMvc.perform(get("/api/test/business-error"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.data").doesNotExist())
                .andExpect(jsonPath("$.error.code").value("COMMON_004"));
    }

    @Test
    @DisplayName("예상하지 못한 예외는 500 과 eventId 를 반환하고 내부 메시지를 노출하지 않는다")
    void unexpectedException() throws Exception {
        mockMvc.perform(get("/api/test/unexpected-error"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("COMMON_999"))
                .andExpect(jsonPath("$.error.detail.eventId").isNotEmpty())
                .andExpect(jsonPath("$.error.message").value("서버 내부 오류가 발생했습니다."));
    }

    @Test
    @DisplayName("필수 파라미터가 없으면 400 과 field 정보를 반환한다")
    void missingParameter() throws Exception {
        mockMvc.perform(get("/api/test/param"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("COMMON_001"))
                .andExpect(jsonPath("$.error.detail.field").value("value"));
    }

    @Test
    @DisplayName("파라미터 타입이 맞지 않으면 400 과 field 정보를 반환한다")
    void typeMismatch() throws Exception {
        mockMvc.perform(get("/api/test/param").param("value", "not-a-number"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("COMMON_001"))
                .andExpect(jsonPath("$.error.detail.field").value("value"));
    }
}
