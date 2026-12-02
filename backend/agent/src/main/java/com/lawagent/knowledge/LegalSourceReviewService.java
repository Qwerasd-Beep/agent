package com.lawagent.knowledge;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LegalSourceReviewService {

    private final LegalKnowledgeRepository knowledgeRepository;
    private final LegalKnowledgeIndexer knowledgeIndexer;

    public LegalSourceReviewService(LegalKnowledgeRepository knowledgeRepository,
                                    LegalKnowledgeIndexer knowledgeIndexer) {
        this.knowledgeRepository = knowledgeRepository;
        this.knowledgeIndexer = knowledgeIndexer;
    }

    @Transactional
    public LegalSourceRecord approve(String sourceId) {
        knowledgeRepository.updateReviewStatus(sourceId, true, "REVIEWED");
        LegalSourceRecord source = knowledgeRepository.findById(sourceId)
                .orElseThrow(() -> new IllegalArgumentException("法规来源不存在"));
        knowledgeIndexer.index(source);
        return source;
    }

    @Transactional
    public LegalSourceRecord reject(String sourceId, String reason) {
        String status = reason == null || reason.isBlank()
                ? "REJECTED" : "REJECTED: " + reason.trim();
        knowledgeRepository.updateReviewStatus(sourceId, false, status);
        return knowledgeRepository.findById(sourceId)
                .orElseThrow(() -> new IllegalArgumentException("法规来源不存在"));
    }
}
