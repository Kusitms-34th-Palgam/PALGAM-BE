package com.palgam.global.ai;

import java.util.List;

record ClaudeMessageResponse(List<ContentBlock> content) {

    record ContentBlock(String type, String text) {
    }
}
