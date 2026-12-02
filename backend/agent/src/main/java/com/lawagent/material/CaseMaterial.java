package com.lawagent.material;

import java.time.Instant;
import java.util.UUID;

public record CaseMaterial(
        UUID id,
        UUID caseId,
        String originalName,
        String contentType,
        long sizeBytes,
        String extractedText,
        Instant createdAt
) {
}
