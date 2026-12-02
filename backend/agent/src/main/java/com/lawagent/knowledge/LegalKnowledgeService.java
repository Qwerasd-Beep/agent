package com.lawagent.knowledge;

import com.lawagent.common.ApiException;
import com.lawagent.config.LawAgentProperties;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;
import java.time.LocalDate;

@Service
public class LegalKnowledgeService {

    private final VectorStore legalVectorStore;
    private final LawAgentProperties properties;
    private final LegalCitationPolicy citationPolicy;

    public LegalKnowledgeService(@Qualifier("legalVectorStore") VectorStore legalVectorStore,
                                 LawAgentProperties properties,
                                 LegalCitationPolicy citationPolicy) {
        this.legalVectorStore = legalVectorStore;
        this.properties = properties;
        this.citationPolicy = citationPolicy;
    }

    public List<LegalCitation> retrieve(String query) {
        try {
            List<Document> documents = legalVectorStore.similaritySearch(
                    SearchRequest.builder()
                            .query(query)
                            .topK(properties.knowledge().topK())
                            .similarityThreshold(properties.knowledge().similarityThreshold())
                            .build());
            return documents.stream()
                    .map(this::toCitation)
                    .filter(citation -> citationPolicy.isUsable(citation, LocalDate.now()))
                    .distinct()
                    .toList();
        } catch (Exception exception) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "KNOWLEDGE_UNAVAILABLE",
                    "法规检索服务暂时不可用，请稍后重试");
        }
    }

    private LegalCitation toCitation(Document document) {
        var metadata = document.getMetadata();
        return new LegalCitation(
                value(metadata.get("sourceId")),
                value(metadata.get("title")),
                value(metadata.get("documentNumber")),
                value(metadata.get("article")),
                value(metadata.get("excerpt")),
                value(metadata.get("officialUrl")),
                value(metadata.get("effectiveAt")),
                value(metadata.get("sourceLevel")),
                value(metadata.get("effectiveTo")),
                value(metadata.get("reviewStatus"))
        );
    }

    private String value(Object value) {
        return value == null ? "" : value.toString();
    }
}
