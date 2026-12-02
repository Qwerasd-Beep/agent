package com.lawagent.knowledge;

import com.lawagent.config.LegalFeatureProperties;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
public class LegalKnowledgeIndexer {

    private static final int EMBEDDING_BATCH_SIZE = 10;

    private final VectorStore legalVectorStore;
    private final LegalArticleChunker articleChunker;
    private final LegalFeatureProperties properties;

    public LegalKnowledgeIndexer(@Qualifier("legalVectorStore") VectorStore legalVectorStore,
                                 LegalArticleChunker articleChunker,
                                 LegalFeatureProperties properties) {
        this.legalVectorStore = legalVectorStore;
        this.articleChunker = articleChunker;
        this.properties = properties;
    }

    public void index(LegalSourceRecord source) {
        List<Document> chunks = articleChunker
                .chunk(source, properties.rag().maxChunkChars())
                .stream()
                .map(this::toDocument)
                .toList();
        for (int start = 0; start < chunks.size(); start += EMBEDDING_BATCH_SIZE) {
            int end = Math.min(start + EMBEDDING_BATCH_SIZE, chunks.size());
            legalVectorStore.add(new ArrayList<>(chunks.subList(start, end)));
        }
    }

    private Document toDocument(LegalSourceRecord source) {
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("sourceId", source.parentSourceId() == null
                ? source.id() : source.parentSourceId());
        metadata.put("chunkId", source.id());
        metadata.put("title", source.title());
        metadata.put("documentNumber", nullSafe(source.documentNumber()));
        metadata.put("article", source.article());
        metadata.put("excerpt", source.excerpt());
        metadata.put("officialUrl", nullSafe(source.officialUrl()));
        metadata.put("effectiveAt", nullSafe(source.effectiveAt()));
        metadata.put("effectiveTo", nullSafe(source.effectiveTo()));
        metadata.put("sourceLevel", nullSafe(source.sourceLevel()));
        metadata.put("topics", source.topics() == null ? List.of() : source.topics());
        metadata.put("region", nullSafe(source.region()));
        metadata.put("reviewStatus", nullSafe(source.reviewStatus()));
        metadata.put("chunkIndex", source.chunkIndex());
        String id = UUID.nameUUIDFromBytes(source.id().getBytes(StandardCharsets.UTF_8)).toString();
        return new Document(id, source.excerpt(), metadata);
    }

    private String nullSafe(String value) {
        return value == null ? "" : value;
    }
}
