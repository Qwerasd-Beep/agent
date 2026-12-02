package com.lawagent.knowledge.provider;

import com.lawagent.knowledge.LegalCitation;
import com.lawagent.knowledge.LegalKnowledgeService;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class LocalLegalKnowledgeProvider implements LegalKnowledgeProvider {

    private final LegalKnowledgeService knowledgeService;

    public LocalLegalKnowledgeProvider(LegalKnowledgeService knowledgeService) {
        this.knowledgeService = knowledgeService;
    }

    @Override
    public String providerName() {
        return "local";
    }

    @Override
    public List<LegalCitation> retrieve(String query) {
        return knowledgeService.retrieve(query);
    }
}
