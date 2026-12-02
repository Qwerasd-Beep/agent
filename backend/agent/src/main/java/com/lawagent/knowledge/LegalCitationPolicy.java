package com.lawagent.knowledge;

import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Set;

@Component
public class LegalCitationPolicy {

    private static final Set<String> ALLOWED_SOURCE_LEVELS = Set.of(
            "LAW",
            "JUDICIAL_INTERPRETATION",
            "ADMINISTRATIVE_REGULATION",
            "DEPARTMENT_RULE",
            "OFFICIAL_PAGE"
    );

    public boolean isUsable(LegalCitation citation, LocalDate asOf) {
        if (citation == null || blank(citation.sourceId()) || blank(citation.title())
                || blank(citation.article()) || blank(citation.excerpt())
                || blank(citation.officialUrl())
                || !ALLOWED_SOURCE_LEVELS.contains(citation.sourceLevel())) {
            return false;
        }
        if (!blank(citation.reviewStatus())
                && !"REVIEWED".equalsIgnoreCase(citation.reviewStatus())) {
            return false;
        }
        LocalDate effectiveAt = parse(citation.effectiveAt());
        if (effectiveAt != null && effectiveAt.isAfter(asOf)) {
            return false;
        }
        LocalDate effectiveTo = parse(citation.effectiveTo());
        return effectiveTo == null || !effectiveTo.isBefore(asOf);
    }

    private LocalDate parse(String value) {
        if (blank(value)) {
            return null;
        }
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException exception) {
            return null;
        }
    }

    private boolean blank(String value) {
        return value == null || value.isBlank();
    }
}
