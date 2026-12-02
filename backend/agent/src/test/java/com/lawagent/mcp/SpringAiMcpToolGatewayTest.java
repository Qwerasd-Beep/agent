package com.lawagent.mcp;

import com.lawagent.auth.LawPrincipal;
import com.lawagent.auth.UserAccount;
import com.lawagent.config.LegalFeatureProperties;
import org.junit.jupiter.api.Test;
import org.springframework.ai.mcp.SyncMcpToolCallbackProvider;
import org.springframework.ai.support.ToolCallbacks;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.beans.factory.ObjectProvider;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class SpringAiMcpToolGatewayTest {

    @Test
    void shouldExposeOnlyAllowedMcpToolsAndAuditCalls() {
        ToolCallback allowed = ToolCallbacks.from(new ReadOnlyTools())[0];
        ToolCallback denied = ToolCallbacks.from(new DisallowedTools())[0];
        SyncMcpToolCallbackProvider provider = mock(SyncMcpToolCallbackProvider.class);
        when(provider.getToolCallbacks()).thenReturn(new ToolCallback[]{allowed, denied});
        @SuppressWarnings("unchecked")
        ObjectProvider<SyncMcpToolCallbackProvider> providerHolder = mock(ObjectProvider.class);
        when(providerHolder.getIfAvailable()).thenReturn(provider);
        McpAuditRepository auditRepository = mock(McpAuditRepository.class);
        LegalFeatureProperties properties = new LegalFeatureProperties(
                new LegalFeatureProperties.Agent(true, 8),
                new LegalFeatureProperties.Rag(true, true, 3, "local",
                        new LegalFeatureProperties.Cloud(false, ""), 4000),
                new LegalFeatureProperties.Mcp(true, List.of("legal-local"),
                        List.of("searchReviewedLaw")),
                new LegalFeatureProperties.OfficialSources(List.of("www.gov.cn"), 1024, 1000));
        SpringAiMcpToolGateway gateway = new SpringAiMcpToolGateway(
                properties, providerHolder, auditRepository);
        LawPrincipal principal = new LawPrincipal(UUID.randomUUID(), "user", "encoded",
                "用户", UserAccount.Role.USER, true);
        UUID caseId = UUID.randomUUID();

        List<ToolCallback> callbacks = gateway.reviewedToolCallbacks(principal, caseId);

        assertEquals(1, callbacks.size());
        callbacks.get(0).call("{}");
        verify(auditRepository).record(eq(principal.userId()), eq(caseId), eq("legal-local"),
                eq("searchReviewedLaw"), eq("SUCCESS"), anyMap());
    }

    static class ReadOnlyTools {
        @Tool(description = "只读检索")
        public String searchReviewedLaw() {
            return "ok";
        }
    }

    static class DisallowedTools {
        @Tool(description = "不应开放")
        public String writeArbitraryFile() {
            return "denied";
        }
    }
}
