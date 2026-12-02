package com.lawagent.agent;

import com.lawagent.chat.LegalAnalysis;
import com.lawagent.knowledge.LegalCitation;

import java.util.List;
import java.util.UUID;

public record LegalWorkflowResult(
        UUID workflowId,
        String factCheck,
        LegalAnalysis analysis,
        List<LegalCitation> citations,
        String evidenceChecklist,
        String answer
) {
}
