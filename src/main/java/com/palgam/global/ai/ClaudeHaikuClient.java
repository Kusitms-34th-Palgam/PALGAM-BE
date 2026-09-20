package com.palgam.global.ai;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Anthropic Claude Haiku 호출 클라이언트. {@code CLAUDE_API_KEY}가 비어 있거나 호출이
 * 실패하면 예외를 던지지 않고 {@code null}을 반환한다 — 이 클라이언트를 쓰는 기능은
 * AI 요약이 없어도 나머지 응답은 정상적으로 내려가야 한다(선택적 부가 기능).
 */
@Component
public class ClaudeHaikuClient {

    private static final Logger log = LoggerFactory.getLogger(ClaudeHaikuClient.class);
    private static final String API_URL = "https://api.anthropic.com/v1/messages";
    private static final String ANTHROPIC_VERSION = "2023-06-01";
    private static final int MAX_TOKENS = 400;

    private final RestClient restClient;
    private final String apiKey;
    private final String model;

    public ClaudeHaikuClient(@Value("${claude.api-key}") String apiKey,
                             @Value("${claude.model}") String model) {
        this.restClient = RestClient.builder().baseUrl(API_URL).build();
        this.apiKey = apiKey;
        this.model = model;
    }

    public String generateText(String prompt) {
        if (apiKey == null || apiKey.isBlank()) {
            log.warn("CLAUDE_API_KEY가 설정되지 않아 Claude Haiku 호출을 건너뜁니다.");
            return null;
        }
        try {
            ClaudeMessageResponse response = restClient.post()
                    .header("x-api-key", apiKey)
                    .header("anthropic-version", ANTHROPIC_VERSION)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new ClaudeMessageRequest(
                            model, MAX_TOKENS, List.of(new ClaudeMessageRequest.Message("user", prompt))))
                    .retrieve()
                    .body(ClaudeMessageResponse.class);
            if (response == null || response.content() == null || response.content().isEmpty()) {
                return null;
            }
            return response.content().get(0).text();
        } catch (RestClientException e) {
            log.error("Claude Haiku 호출 실패", e);
            return null;
        }
    }
}
