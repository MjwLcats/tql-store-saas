package com.tql.store.ai.agent;

import java.util.List;

public record AgentChatResponse(
        String conversationId,
        String answer,
        String model,
        String responseType,
        List<String> suggestedReplies) {

    public static AgentChatResponse answer(String conversationId, String answer, String model) {
        return new AgentChatResponse(conversationId, answer, model, "ANSWER", List.of());
    }

    public static AgentChatResponse clarification(
            String conversationId, String answer, String model, List<String> suggestedReplies) {
        return new AgentChatResponse(conversationId, answer, model, "CLARIFICATION", suggestedReplies);
    }
}
