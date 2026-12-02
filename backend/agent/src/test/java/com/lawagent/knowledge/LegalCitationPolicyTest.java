package com.lawagent.knowledge;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LegalCitationPolicyTest {

    private final LegalCitationPolicy policy = new LegalCitationPolicy();

    @Test
    void shouldAcceptOnlyReviewedCurrentOfficialCitation() {
        LegalCitation valid = citation("REVIEWED", "2021-01-01", null);
        LegalCitation pending = citation("PENDING_REVIEW", "2021-01-01", null);
        LegalCitation expired = citation("REVIEWED", "2020-01-01", "2024-12-31");
        LegalCitation future = citation("REVIEWED", "2027-01-01", null);
        LegalCitation unknownLevel = new LegalCitation("source", "法规", "文号", "第一条",
                "正文", "https://www.gov.cn/test", "2021-01-01", "BLOG", null, "REVIEWED");
        LegalCitation noOfficialUrl = new LegalCitation("source", "法规", "文号", "第一条",
                "正文", "", "2021-01-01", "LAW", null, "REVIEWED");

        LocalDate asOf = LocalDate.of(2026, 12, 2);

        assertTrue(policy.isUsable(valid, asOf));
        assertFalse(policy.isUsable(pending, asOf));
        assertFalse(policy.isUsable(expired, asOf));
        assertFalse(policy.isUsable(future, asOf));
        assertFalse(policy.isUsable(unknownLevel, asOf));
        assertFalse(policy.isUsable(noOfficialUrl, asOf));
    }

    private LegalCitation citation(String status, String effectiveAt, String effectiveTo) {
        return new LegalCitation("source", "法规", "文号", "第一条", "正文",
                "https://www.gov.cn/test", effectiveAt, "LAW", effectiveTo, status);
    }
}
