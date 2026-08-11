package com.tql.store.ai.agent;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AgentChatRequest(
        String conversationId,
        @NotBlank(message = "请输入问题")
        @Size(max = 1000, message = "问题不能超过1000字")
        String message
) {
}
