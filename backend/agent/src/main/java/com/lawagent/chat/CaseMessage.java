package com.lawagent.chat;

import com.lawagent.knowledge.LegalCitation;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CaseMessage(
        UUID id,
        UUID caseId,
        String role,
        String content,
        List<LegalCitation> citations,
        Instant createdAt
) {
}
