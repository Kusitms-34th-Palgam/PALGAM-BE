package com.palgam.global.ai;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

record ClaudeMessageRequest(String model, @JsonProperty("max_tokens") int maxTokens, List<Message> messages) {

    record Message(String role, String content) {
    }
}
