package com.lawagent.document;

import java.time.Instant;
import java.util.UUID;

public record LegalDocument(
        UUID id,
        UUID caseId,
        LegalTemplateType templateType,
        String title,
        String content,
        int version,
        Instant createdAt
) {
}
