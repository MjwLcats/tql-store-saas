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
    private final MerchantAgentContextService contextService;
    private final MerchantAgentDialoguePolicy dialoguePolicy;
    private final String model;

    public MerchantAgentService(
            JdbcTemplate jdbcTemplate,
            RestClient.Builder restClientBuilder,
            ObjectMapper objectMapper,
            MerchantAgentContextService contextService,
            MerchantAgentDialoguePolicy dialoguePolicy,
            @Value("${agent.ollama-base-url:http://127.0.0.1:11434}") String baseUrl,
            @Value("${agent.model:qwen3:8b}") String model) {
        this.jdbcTemplate = jdbcTemplate;
        this.ollamaClient = restClientBuilder.baseUrl(baseUrl).build();
        this.objectMapper = objectMapper;
        this.contextService = contextService;
        this.dialoguePolicy = dialoguePolicy;
        this.model = model;
    }

    @Transactional
    public AgentChatResponse chat(Long tenantId, Long userId, String displayName, AgentChatRequest request) {
        String question = request.message().trim();
        String conversationId = resolveConversation(tenantId, userId, request.conversationId(), question);
        String previousQuestion = latestUserQuestion(tenantId, conversationId);
        String previousAnswer = latestAssistantAnswer(tenantId, conversationId);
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
            List<AgentStoreView> accessibleStores = contextService.accessibleStores(tenantId, userId);
            if (dialoguePolicy.asksStoreContext(question)) {
                AgentChatResponse storeContextResponse = storeContextResponse(conversationId, accessibleStores);
                saveAssistantMessage(tenantId, conversationId, storeContextResponse.answer());
                finishRun(runId, "SUCCESS", startedAt, null);
                return storeContextResponse;
            }
            String effectiveQuestion = isStoreClarification(previousAnswer) && previousQuestion != null
                    ? previousQuestion : question;
            MerchantAgentDialoguePolicy.StoreSelection selection = dialoguePolicy.selectStores(
                    question, accessibleStores);

            if (dialoguePolicy.requiresBusinessData(effectiveQuestion)) {
                AgentChatResponse governedResponse = governedDataResponse(
                        conversationId, effectiveQuestion, accessibleStores, selection);
                saveAssistantMessage(tenantId, conversationId, governedResponse.answer());
                finishRun(runId, "SUCCESS", startedAt, null);
                return governedResponse;
            }

            String answer = generate(displayName, accessibleStores, recentMessages(tenantId, conversationId));
            saveAssistantMessage(tenantId, conversationId, answer);
            finishRun(runId, "SUCCESS", startedAt, null);
            return AgentChatResponse.answer(conversationId, answer, model);
        } catch (Exception exception) {
            finishRun(runId, "FAILED", startedAt, "Agent依赖服务不可用");
            String fallback = "同庆楼 Agent 当前无法读取门店上下文或连接本地模型。请确认 system 服务与 Ollama 均已启动后重试；你的问题已经安全保存在当前租户会话中。";
            saveAssistantMessage(tenantId, conversationId, fallback);
            return AgentChatResponse.answer(conversationId, fallback, model);
        }
    }

    private AgentChatResponse governedDataResponse(
            String conversationId,
            String question,
            List<AgentStoreView> accessibleStores,
            MerchantAgentDialoguePolicy.StoreSelection selection) {
        if (accessibleStores.isEmpty()) {
            return AgentChatResponse.clarification(conversationId,
                    "**需要先确认数据权限**\n\n当前账号没有可访问的启用门店，暂时无法查询“%s”。请联系管理员配置主门店或授权门店。"
                            .formatted(question), model, List.of());
        }
        if (accessibleStores.size() > 1 && !selection.resolved()) {
            List<String> replies = new java.util.ArrayList<>();
            replies.add("查看所有门店");
            accessibleStores.stream().limit(8).map(AgentStoreView::name).forEach(replies::add);
            String storeList = accessibleStores.stream().limit(8)
                    .map(AgentStoreView::name).collect(java.util.stream.Collectors.joining("、"));
            String more = accessibleStores.size() > 8 ? "等%d家门店".formatted(accessibleStores.size()) : "";
            return AgentChatResponse.clarification(conversationId,
                    "**请选择查询范围**\n\n你当前可查看：%s%s。\n\n要看**所有门店汇总**，还是某一家门店？"
                            .formatted(storeList, more), model, replies);
        }

        List<AgentStoreView> selectedStores = accessibleStores.size() == 1
                ? accessibleStores : selection.stores();
        String scopeName = selection.allStores()
                ? "全部%d家门店".formatted(accessibleStores.size())
                : selectedStores.stream().map(AgentStoreView::name)
                .collect(java.util.stream.Collectors.joining("、"));
        return AgentChatResponse.answer(conversationId,
                "**查询范围已确认**\n\n- 范围：**%s**\n- 问题：%s\n\n**当前无法给出真实数字**\n\n系统尚未接入门店营业额等经营指标数据源。范围已经确认，但我不会根据模型推测或编造金额。接入营业额事实表或经营数据接口后，可直接按该范围查询。"
                        .formatted(scopeName, question), model);
    }

    private AgentChatResponse storeContextResponse(
            String conversationId, List<AgentStoreView> accessibleStores) {
        if (accessibleStores.isEmpty()) {
            return AgentChatResponse.answer(conversationId,
                    "**当前未配置门店**\n\n系统没有查到该登录账号的主门店或授权门店，请联系管理员检查用户的门店权限配置。",
                    model);
        }
        String primaryStore = accessibleStores.stream()
                .filter(AgentStoreView::primary)
                .map(AgentStoreView::name)
                .findFirst()
                .orElse("未设置");
        String storeList = accessibleStores.stream()
                .map(store -> "- %s%s".formatted(store.name(), store.primary() ? "（主门店）" : ""))
                .collect(java.util.stream.Collectors.joining("\n"));
        return AgentChatResponse.answer(conversationId,
                "**你的门店信息**\n\n- 主门店：**%s**\n- 可访问门店：**%d 家**\n\n%s\n\n后续查询经营数据时，我只会在以上门店范围内处理。"
                        .formatted(primaryStore, accessibleStores.size(), storeList), model);
    }

    private boolean isStoreClarification(String answer) {
        return answer != null && answer.contains("请选择查询范围");
    }

    private String latestUserQuestion(Long tenantId, String conversationId) {
        return latestMessage(tenantId, conversationId, "USER");
    }

    private String latestAssistantAnswer(Long tenantId, String conversationId) {
        return latestMessage(tenantId, conversationId, "ASSISTANT");
    }

    private String latestMessage(Long tenantId, String conversationId, String role) {
        List<String> messages = jdbcTemplate.queryForList("""
                SELECT content FROM ai_agent_message
                WHERE tenant_id = ? AND conversation_id = ? AND role = ?
                ORDER BY id DESC LIMIT 1
                """, String.class, tenantId, conversationId, role);
        return messages.isEmpty() ? null : messages.get(0);
    }

    private void saveAssistantMessage(Long tenantId, String conversationId, String answer) {
        jdbcTemplate.update("""
                INSERT INTO ai_agent_message (tenant_id, conversation_id, role, content, model_name)
                VALUES (?, ?, 'ASSISTANT', ?, ?)
                """, tenantId, conversationId, answer, model);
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

    private String generate(
            String displayName, List<AgentStoreView> accessibleStores, List<Map<String, String>> history) throws Exception {
        String storeContext = accessibleStores.isEmpty() ? "无可访问门店"
                : "共%d家；示例：%s%s".formatted(
                        accessibleStores.size(),
                        accessibleStores.stream().limit(10).map(AgentStoreView::name)
                                .collect(java.util.stream.Collectors.joining("、")),
                        accessibleStores.size() > 10 ? "等" : "");
        String systemPrompt = """
                你是同庆楼商家工作台中的经营助手，当前服务对象是%s。
                当前用户可访问的门店范围：%s。该范围由系统按租户和用户权限查询，不能扩大。
                使用简洁、专业、可执行的中文回答餐饮门店经营、成本、盘点、内容运营和人员协同问题。
                涉及具体门店、金额、销量、库存、员工或时间范围的数据问题由系统在调用你之前完成范围确认；
                如果上下文中没有明确提供查询结果，不得编造任何经营数字、门店事实、优惠、食品功效或制度。
                优先给出结论和行动清单，不输出冗长免责声明，不声称已执行任何业务操作。
                """.formatted(displayName, storeContext);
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
