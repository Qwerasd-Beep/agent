package com.lawagent.knowledge;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record LegalSourceRecord(
        String id,
        String title,
        String documentNumber,
        String issuer,
        String jurisdiction,
        String article,
        String excerpt,
        String officialUrl,
        String effectiveAt,
        String sourceLevel,
        List<String> topics,
        String region,
        String effectiveTo,
        String reviewStatus,
        String parentSourceId,
        int chunkIndex
) {
    public LegalSourceRecord(String id, String title, String documentNumber, String issuer,
                             String jurisdiction, String article, String excerpt,
                             String officialUrl, String effectiveAt) {
        this(id, title, documentNumber, issuer, jurisdiction, article, excerpt, officialUrl,
                effectiveAt, "LAW", List.of(), "全国", null, "REVIEWED", id, 0);
    }
}
