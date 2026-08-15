package com.tql.store.ai.agent;

import com.tql.store.common.api.ApiResponse;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MerchantAgentControllerTest {

    private final MerchantAgentService service = mock(MerchantAgentService.class);
    private final MerchantAgentController controller = new MerchantAgentController(service);

    @Test
    void merchantCanChatWithinGatewayIdentity() {
        AgentChatRequest request = new AgentChatRequest(null, "如何降低损耗？");
        AgentChatResponse result = AgentChatResponse.answer("conversation-1", "先核对领用和报损。", "qwen3:8b");
        when(service.chat(10001L, 2L, "店长", request)).thenReturn(result);

        ApiResponse<AgentChatResponse> response = controller.chat(10001L, 2L, "MERCHANT", "店长", request);

        assertEquals(200, response.code());
        assertEquals(result, response.data());
        verify(service).chat(10001L, 2L, "店长", request);
    }

    @Test
    void platformClientCannotUseMerchantAgent() {
        AgentChatRequest request = new AgentChatRequest(null, "查看全部商户");

        assertThrows(SecurityException.class,
                () -> controller.chat(0L, 1L, "PLATFORM", "平台管理员", request));
    }

    @Test
    void messageHistoryKeepsTenantAndUserScope() {
        when(service.messages(10001L, 2L, "conversation-1")).thenReturn(List.of());

        controller.messages("conversation-1", 10001L, 2L, "MERCHANT");

        verify(service).messages(10001L, 2L, "conversation-1");
    }
}
