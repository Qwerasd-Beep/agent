package com.lawagent.agent.model;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record LegalWorkflowStep(
        UUID id,
        UUID workflowId,
        int stepNumber,
        LegalWorkflowAction action,
        String status,
        Map<String, Object> input,
        Map<String, Object> output,
        String errorMessage,
        Instant startedAt,
        Instant finishedAt
) {
}
