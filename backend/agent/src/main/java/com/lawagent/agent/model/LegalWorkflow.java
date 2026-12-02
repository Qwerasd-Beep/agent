package com.lawagent.agent.model;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record LegalWorkflow(
        UUID id,
        UUID caseId,
        UUID userId,
        String goal,
        LegalAgentState state,
        int currentStep,
        int maxSteps,
        Map<String, Object> result,
        String errorMessage,
        Instant startedAt,
        Instant updatedAt,
        Instant finishedAt
) {
}
