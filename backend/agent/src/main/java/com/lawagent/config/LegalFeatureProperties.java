package com.lawagent.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "law-agent.features")
public record LegalFeatureProperties(
        Agent agent,
        Rag rag,
        Mcp mcp,
        OfficialSources officialSources
) {
    public record Agent(boolean workflowEnabled, int maxSteps) {
    }

    public record Rag(
            boolean queryRewriteEnabled,
            boolean multiQueryEnabled,
            int maxExpandedQueries,
            String provider,
            Cloud cloud,
            int maxChunkChars
    ) {
    }

    public record Cloud(boolean enabled, String indexName) {
    }

    public record Mcp(boolean clientEnabled, List<String> allowedServers, List<String> allowedTools) {
    }

    public record OfficialSources(List<String> allowedDomains, int maxResponseBytes, int maxTextChars) {
    }
}
