package com.tql.store.ai.agent;

import java.time.LocalDateTime;

public record AgentMessageView(Long id, String role, String content, LocalDateTime createTime) {
}
