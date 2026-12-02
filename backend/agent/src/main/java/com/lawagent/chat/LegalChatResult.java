package com.lawagent.chat;

import com.lawagent.knowledge.LegalCitation;

import java.time.Instant;
import java.util.List;

public record LegalChatResult(
        LegalAnalysis analysis,
        List<LegalCitation> citations,
        String content,
        String disclaimer,
        Instant createdAt
) {
}
