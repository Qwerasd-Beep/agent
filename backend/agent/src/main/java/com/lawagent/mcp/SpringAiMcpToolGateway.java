package com.lawagent.mcp;

import com.lawagent.auth.LawPrincipal;
import com.lawagent.config.LegalFeatureProperties;
import org.springframework.ai.mcp.SyncMcpToolCallbackProvider;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.ai.tool.metadata.ToolMetadata;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
public class SpringAiMcpToolGateway implements McpToolGateway {

    private final LegalFeatureProperties properties;
    private final ObjectProvider<SyncMcpToolCallbackProvider> toolCallbackProvider;
    private final McpAuditRepository auditRepository;

    public SpringAiMcpToolGateway(
            LegalFeatureProperties properties,
            ObjectProvider<SyncMcpToolCallbackProvider> toolCallbackProvider,
            McpAuditRepository auditRepository) {
        this.properties = properties;
        this.toolCallbackProvider = toolCallbackProvider;
        this.auditRepository = auditRepository;
    }

    @Override
    public String providerId() {
        return "spring-ai-mcp";
    }

    @Override
    public List<ToolCallback> reviewedToolCallbacks(LawPrincipal principal, UUID caseId) {
        if (!properties.mcp().clientEnabled()) {
            return List.of();
        }
        SyncMcpToolCallbackProvider provider = toolCallbackProvider.getIfAvailable();
        if (provider == null) {
            return List.of();
        }
        List<String> allowedTools = properties.mcp().allowedTools() == null
                ? List.of() : properties.mcp().allowedTools();
        return Arrays.stream(provider.getToolCallbacks())
                .filter(callback -> isAllowed(callback.getToolDefinition().name(), allowedTools))
                .map(callback -> new AuditedToolCallback(
                        callback, auditRepository, principal, caseId,
                        auditServerName(callback.getToolDefinition().name())))
                .map(ToolCallback.class::cast)
                .toList();
    }

    private boolean isAllowed(String toolName, List<String> allowedTools) {
        if (allowedTools.isEmpty()) {
            return false;
        }
        return allowedTools.stream().anyMatch(allowed ->
                toolName.equals(allowed)
                        || toolName.endsWith("_" + allowed)
                        || toolName.endsWith("__" + allowed));
    }

    private String auditServerName(String toolName) {
        List<String> allowedServers = properties.mcp().allowedServers();
        if (allowedServers != null) {
            for (String server : allowedServers) {
                if (toolName.startsWith(server + "_") || toolName.startsWith(server + "__")) {
                    return server;
                }
            }
        }
        return "legal-local";
    }

    private record AuditedToolCallback(
            ToolCallback delegate,
            McpAuditRepository auditRepository,
            LawPrincipal principal,
            UUID caseId,
            String serverName
    ) implements ToolCallback {

        @Override
        public ToolDefinition getToolDefinition() {
            return delegate.getToolDefinition();
        }

        @Override
        public ToolMetadata getToolMetadata() {
            return delegate.getToolMetadata();
        }

        @Override
        public String call(String toolInput) {
            return auditedCall(toolInput);
        }

        @Override
        public String call(String toolInput, org.springframework.ai.chat.model.ToolContext toolContext) {
            return auditedCall(toolInput, toolContext);
        }

        private String auditedCall(String toolInput) {
            return auditedCall(toolInput, null);
        }

        private String auditedCall(String toolInput,
                                   org.springframework.ai.chat.model.ToolContext toolContext) {
            String toolName = delegate.getToolDefinition().name();
            int inputSize = toolInput == null ? 0 : toolInput.length();
            try {
                String result = toolContext == null
                        ? delegate.call(toolInput)
                        : delegate.call(toolInput, toolContext);
                auditRepository.record(principal.userId(), caseId, serverName, toolName,
                        "SUCCESS", Map.of("inputChars", inputSize));
                return result;
            } catch (RuntimeException exception) {
                auditRepository.record(principal.userId(), caseId, serverName, toolName,
                        "ERROR", Map.of("inputChars", inputSize,
                                "errorType", exception.getClass().getSimpleName()));
                throw exception;
            }
        }
    }
}
