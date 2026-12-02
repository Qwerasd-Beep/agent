package com.lawagent.knowledge;

import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;

@Service
public class OfficialLegalDocumentImportService {

    private final OfficialLegalPageService pageService;
    private final LegalKnowledgeRepository knowledgeRepository;

    public OfficialLegalDocumentImportService(OfficialLegalPageService pageService,
                                              LegalKnowledgeRepository knowledgeRepository) {
        this.pageService = pageService;
        this.knowledgeRepository = knowledgeRepository;
    }

    public LegalSourceRecord importPending(String url, String title, String documentNumber,
                                           String article, String effectiveAt) {
        OfficialLegalPage page = pageService.read(url);
        String resolvedTitle = title == null || title.isBlank() ? page.title() : title.trim();
        if (resolvedTitle.isBlank() || article == null || article.isBlank()) {
            throw new IllegalArgumentException("法规名称和条文编号不能为空");
        }
        String stableKey = page.url() + "|" + article.trim();
        LegalSourceRecord source = new LegalSourceRecord(
                "official-" + sha256(stableKey).substring(0, 24),
                resolvedTitle,
                documentNumber,
                "官方来源（待人工核验）",
                "中国大陆",
                article.trim(),
                page.text(),
                page.url(),
                effectiveAt,
                "OFFICIAL_PAGE",
                List.of(),
                "全国",
                null,
                "PENDING_REVIEW",
                null,
                0
        );
        knowledgeRepository.saveSource(source, sha256(page.text()), false, false);
        return source;
    }

    private String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception exception) {
            throw new IllegalStateException("官方来源摘要计算失败", exception);
        }
    }
}
