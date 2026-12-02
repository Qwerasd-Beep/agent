package com.lawagent.casefile;

import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record CaseFacts(
        @Size(max = 500) String userRole,
        @Size(max = 500) String counterparty,
        @Size(max = 4000) String timeline,
        @Size(max = 2000) String objective,
        @Size(max = 200) String amount,
        LocalDate importantDate,
        @Size(max = 3000) String knownDeadline,
        @Size(max = 3000) String existingEvidence
) {
}
