package com.lawagent.knowledge.provider;

import com.lawagent.knowledge.LegalCitation;

import java.util.List;

public interface LegalKnowledgeProvider {

    String providerName();

    List<LegalCitation> retrieve(String query);
}
