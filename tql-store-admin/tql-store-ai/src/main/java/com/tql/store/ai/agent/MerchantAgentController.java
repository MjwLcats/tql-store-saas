package com.tql.store.ai.agent;

import com.tql.store.common.api.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/ai/merchant-agent")
public class MerchantAgentController {

    private final MerchantAgentService merchantAgentService;

    public MerchantAgentController(MerchantAgentService merchantAgentService) {
        this.merchantAgentService = merchantAgentService;
    }

    @PostMapping("/chat")
    public ApiResponse<AgentChatResponse> chat(
            @RequestHeader("X-Tenant-Id") Long tenantId,
            @RequestHeader("X-User-Id") Long userId,
            @RequestHeader("X-Client-Type") String clientType,
            @RequestHeader(value = "X-Display-Name", defaultValue = "商家用户") String displayName,
            @Valid @RequestBody AgentChatRequest request) {
        requireMerchant(clientType);
        return ApiResponse.success(merchantAgentService.chat(tenantId, userId, displayName, request));
    }

    @GetMapping("/conversations/{conversationId}/messages")
    public ApiResponse<List<AgentMessageView>> messages(
            @PathVariable String conversationId,
            @RequestHeader("X-Tenant-Id") Long tenantId,
            @RequestHeader("X-User-Id") Long userId,
            @RequestHeader("X-Client-Type") String clientType) {
        requireMerchant(clientType);
        return ApiResponse.success(merchantAgentService.messages(tenantId, userId, conversationId));
    }

    private void requireMerchant(String clientType) {
        if (!"MERCHANT".equalsIgnoreCase(clientType)) {
            throw new SecurityException("当前端不允许使用商家智能体");
        }
    }
}
