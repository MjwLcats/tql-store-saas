package com.tql.store.ai.agent;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class MerchantAgentService {

    private static final String AGENT_CODE = "TQL_STORE_MANAGER";
    private final JdbcTemplate jdbcTemplate;
    private final RestClient ollamaClient;
    private final ObjectMapper objectMapper;
    private final String model;

    public MerchantAgentService(
            JdbcTemplate jdbcTemplate,
            RestClient.Builder restClientBuilder,
            ObjectMapper objectMapper,
            @Value("${agent.ollama-base-url:http://127.0.0.1:11434}") String baseUrl,
            @Value("${agent.model:qwen3:8b}") String model) {
        this.jdbcTemplate = jdbcTemplate;
        this.ollamaClient = restClientBuilder.baseUrl(baseUrl).build();
        this.objectMapper = objectMapper;
        this.model = model;
    }

    @Transactional
    public AgentChatResponse chat(Long tenantId, Long userId, String displayName, AgentChatRequest request) {
        String question = request.message().trim();
        String conversationId = resolveConversation(tenantId, userId, request.conversationId(), question);
        jdbcTemplate.update("""
                INSERT INTO ai_agent_message (tenant_id, conversation_id, user_id, role, content)
                VALUES (?, ?, ?, 'USER', ?)
                """, tenantId, conversationId, userId, question);
        jdbcTemplate.update("UPDATE ai_agent_conversation SET update_time = CURRENT_TIMESTAMP(3) WHERE id = ? AND tenant_id = ?",
                conversationId, tenantId);

        Instant startedAt = Instant.now();
        jdbcTemplate.update("""
                INSERT INTO ai_agent_run (tenant_id, conversation_id, user_id, model_name, status)
                VALUES (?, ?, ?, ?, 'RUNNING')
                """, tenantId, conversationId, userId, model);
        Long runId = jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        try {
            String answer = generate(displayName, recentMessages(tenantId, conversationId));
            jdbcTemplate.update("""
                    INSERT INTO ai_agent_message (tenant_id, conversation_id, role, content, model_name)
                    VALUES (?, ?, 'ASSISTANT', ?, ?)
                    """, tenantId, conversationId, answer, model);
            finishRun(runId, "SUCCESS", startedAt, null);
            return new AgentChatResponse(conversationId, answer, model);
        } catch (Exception exception) {
            finishRun(runId, "FAILED", startedAt, "模型服务不可用");
            String fallback = "同庆楼 Agent 当前无法连接本地模型。请确认 Ollama 已启动并已安装“%s”模型后重试；你的问题已经安全保存在当前租户会话中。".formatted(model);
            jdbcTemplate.update("""
                    INSERT INTO ai_agent_message (tenant_id, conversation_id, role, content, model_name)
                    VALUES (?, ?, 'ASSISTANT', ?, ?)
                    """, tenantId, conversationId, fallback, model);
            return new AgentChatResponse(conversationId, fallback, model);
        }
    }

    public List<AgentMessageView> messages(Long tenantId, Long userId, String conversationId) {
        requireConversation(tenantId, userId, conversationId);
        return jdbcTemplate.query("""
                SELECT id, role, content, create_time
                FROM ai_agent_message
                WHERE tenant_id = ? AND conversation_id = ?
                ORDER BY id
                """, (rs, rowNum) -> new AgentMessageView(
                rs.getLong("id"), rs.getString("role"), rs.getString("content"),
                rs.getTimestamp("create_time").toLocalDateTime()), tenantId, conversationId);
    }

    private String resolveConversation(Long tenantId, Long userId, String requestedId, String question) {
        if (requestedId != null && !requestedId.isBlank()) {
            requireConversation(tenantId, userId, requestedId);
            return requestedId;
        }
        String conversationId = UUID.randomUUID().toString();
        String title = question.length() > 40 ? question.substring(0, 40) : question;
        jdbcTemplate.update("""
                INSERT INTO ai_agent_conversation (id, tenant_id, user_id, agent_code, title)
                VALUES (?, ?, ?, ?, ?)
                """, conversationId, tenantId, userId, AGENT_CODE, title);
        return conversationId;
    }

    private void requireConversation(Long tenantId, Long userId, String conversationId) {
        Integer count = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM ai_agent_conversation
                WHERE id = ? AND tenant_id = ? AND user_id = ? AND status = 'ACTIVE'
                """, Integer.class, conversationId, tenantId, userId);
        if (count == null || count == 0) {
            throw new SecurityException("会话不存在或无权访问");
        }
    }

    private List<Map<String, String>> recentMessages(Long tenantId, String conversationId) {
        return jdbcTemplate.query("""
                SELECT role, content FROM (
                    SELECT id, role, content
                    FROM ai_agent_message
                    WHERE tenant_id = ? AND conversation_id = ?
                    ORDER BY id DESC LIMIT 12
                ) recent ORDER BY id
                """, (rs, rowNum) -> Map.of(
                "role", "USER".equals(rs.getString("role")) ? "user" : "assistant",
                "content", rs.getString("content")), tenantId, conversationId);
    }

    private String generate(String displayName, List<Map<String, String>> history) throws Exception {
        String systemPrompt = """
                你是同庆楼商家工作台中的经营助手，当前服务对象是%s。
                使用简洁、专业、可执行的中文回答餐饮门店经营、成本、盘点、内容运营和人员协同问题。
                当前版本没有实时业务数据查询工具：当问题需要具体门店、金额、销量、库存或员工数据时，必须明确说明无法读取实时数据，
                并告诉用户需要提供哪些数据；不得编造任何经营数字、门店事实、优惠、食品功效或制度。
                优先给出结论和行动清单，不输出冗长免责声明，不声称已执行任何业务操作。
                """.formatted(displayName);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        java.util.ArrayList<Map<String, String>> messages = new java.util.ArrayList<>();
        messages.add(Map.of("role", "system", "content", systemPrompt));
        messages.addAll(history);
        body.put("messages", messages);
        body.put("stream", false);
        body.put("think", false);
        body.put("options", Map.of("temperature", 0.3));
        String raw = ollamaClient.post().uri("/api/chat").contentType(MediaType.APPLICATION_JSON)
                .body(body).retrieve().body(String.class);
        JsonNode root = objectMapper.readTree(raw);
        String answer = root.path("message").path("content").asText().trim();
        if (answer.isBlank()) throw new IllegalStateException("模型未返回内容");
        return answer;
    }

    private void finishRun(Long runId, String status, Instant startedAt, String errorMessage) {
        jdbcTemplate.update("""
                UPDATE ai_agent_run
                SET status = ?, duration_ms = ?, error_message = ?
                WHERE id = ?
                """, status, Duration.between(startedAt, Instant.now()).toMillis(), errorMessage, runId);
    }
}
