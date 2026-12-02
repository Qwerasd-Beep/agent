package com.lawagent.agent.model;

import java.util.Map;

public record LegalWorkflowEvent(
        String type,
        int stepNumber,
        String action,
        Map<String, Object> data
) {
}
