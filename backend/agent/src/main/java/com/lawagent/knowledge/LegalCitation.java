package com.lawagent.knowledge;

public record LegalCitation(
        String sourceId,
        String title,
        String documentNumber,
        String article,
        String excerpt,
        String officialUrl,
        String effectiveAt,
        String sourceLevel,
        String effectiveTo,
        String reviewStatus
) {
    public LegalCitation(String sourceId, String title, String documentNumber, String article,
                         String excerpt, String officialUrl, String effectiveAt) {
        this(sourceId, title, documentNumber, article, excerpt, officialUrl, effectiveAt,
                "", "", "REVIEWED");
    }
}
