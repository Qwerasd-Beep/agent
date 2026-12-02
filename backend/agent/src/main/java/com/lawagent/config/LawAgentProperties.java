package com.lawagent.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.file.Path;
import java.util.List;

@ConfigurationProperties(prefix = "law-agent")
public record LawAgentProperties(
        Path storageRoot,
        long maxUploadBytes,
        int softDeleteDays,
        Knowledge knowledge,
        BootstrapAdmin bootstrapAdmin,
        List<String> allowedOrigins
) {
    public record Knowledge(int topK, double similarityThreshold, boolean seedOnStartup) {
    }

    public record BootstrapAdmin(String username, String password) {
    }
}
