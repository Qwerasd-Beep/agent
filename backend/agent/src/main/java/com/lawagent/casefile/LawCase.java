package com.lawagent.casefile;

import java.time.Instant;
import java.util.UUID;

public record LawCase(
        UUID id,
        UUID userId,
        String title,
        DisputeType disputeType,
        CaseStatus status,
        CaseFacts facts,
        Instant createdAt,
        Instant updatedAt
) {
}
