package com.lawagent.knowledge.provider;

import com.alibaba.cloud.ai.dashscope.api.DashScopeApi;
import com.alibaba.cloud.ai.dashscope.rag.DashScopeDocumentRetriever;
import com.alibaba.cloud.ai.dashscope.rag.DashScopeDocumentRetrieverOptions;
import com.lawagent.knowledge.LegalCitation;
import org.springframework.ai.document.Document;
import org.springframework.ai.rag.Query;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@ConditionalOnProperty(name = "law-agent.features.rag.cloud.enabled", havingValue = "true")
public class CloudLegalKnowledgeProvider implements LegalKnowledgeProvider {

    private final DashScopeDocumentRetriever retriever;

    public CloudLegalKnowledgeProvider(
            @Value("${spring.ai.dashscope.api-key}") String apiKey,
            @Value("${law-agent.features.rag.cloud.index-name}") String indexName) {
        DashScopeApi api = DashScopeApi.builder().apiKey(apiKey).build();
        this.retriever = new DashScopeDocumentRetriever(api,
                DashScopeDocumentRetrieverOptions.builder().indexName(indexName).build());
    }

    @Override
    public String providerName() {
        return "cloud";
    }

    @Override
    public List<LegalCitation> retrieve(String query) {
        return retriever.retrieve(new Query(query)).stream()
                .filter(this::hasRequiredMetadata)
                .map(this::toCitation)
                .toList();
    }

    private boolean hasRequiredMetadata(Document document) {
        return document.getMetadata().get("title") != null
                && document.getMetadata().get("article") != null
                && document.getMetadata().get("officialUrl") != null;
    }

    private LegalCitation toCitation(Document document) {
        var metadata = document.getMetadata();
        return new LegalCitation(
                value(metadata.get("sourceId")),
                value(metadata.get("title")),
                value(metadata.get("documentNumber")),
                value(metadata.get("article")),
                document.getText(),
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
