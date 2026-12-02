package com.lawagent.mcp;

import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(name = "spring.ai.mcp.server.enabled", havingValue = "true")
public class LegalMcpServerConfiguration {

    @Bean
    public ToolCallbackProvider legalReadOnlyMcpTools(LegalMcpReadTools legalMcpReadTools) {
        return MethodToolCallbackProvider.builder()
                .toolObjects(legalMcpReadTools)
                .build();
    }
}
