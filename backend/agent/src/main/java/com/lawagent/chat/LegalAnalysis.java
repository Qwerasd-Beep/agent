package com.lawagent.chat;

import java.util.List;

public record LegalAnalysis(
        String answer,
        List<String> missingFacts,
        List<String> riskWarnings,
        List<String> nextActions
) {
}
