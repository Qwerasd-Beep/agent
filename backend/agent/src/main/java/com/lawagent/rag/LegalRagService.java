package com.lawagent.rag;

import com.lawagent.config.LegalFeatureProperties;
import com.lawagent.knowledge.LegalCitation;
import com.lawagent.knowledge.LegalCitationPolicy;
import com.lawagent.knowledge.provider.CloudLegalKnowledgeProvider;
import com.lawagent.knowledge.provider.LocalLegalKnowledgeProvider;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class LegalRagService {

    private final LegalFeatureProperties properties;
    private final LegalQueryRewriter queryRewriter;
    private final LegalMultiQueryExpander multiQueryExpander;
    private final LocalLegalKnowledgeProvider localProvider;
    private final ObjectProvider<CloudLegalKnowledgeProvider> cloudProvider;
    private final LegalCitationPolicy citationPolicy;

    public LegalRagService(
            LegalFeatureProperties properties,
            LegalQueryRewriter queryRewriter,
            LegalMultiQueryExpander multiQueryExpander,
            LocalLegalKnowledgeProvider localProvider,
            ObjectProvider<CloudLegalKnowledgeProvider> cloudProvider,
            LegalCitationPolicy citationPolicy) {
        this.properties = properties;
        this.queryRewriter = queryRewriter;
        this.multiQueryExpander = multiQueryExpander;
        this.localProvider = localProvider;
        this.cloudProvider = cloudProvider;
        this.citationPolicy = citationPolicy;
    }

    public List<LegalCitation> retrieve(String originalQuery) {
        String baseQuery = properties.rag().queryRewriteEnabled()
                ? queryRewriter.rewrite(originalQuery)
                : originalQuery;
        List<String> queries = new ArrayList<>(multiQueryExpander.expand(baseQuery));
        if (!queries.contains(originalQuery)) {
            queries.add(originalQuery);
        }
        Map<String, LegalCitation> deduplicated = new LinkedHashMap<>();
        for (String query : queries) {
            for (LegalCitation citation : retrieveFromSelectedProvider(query)) {
                if (citationPolicy.isUsable(citation, LocalDate.now())) {
                    deduplicated.putIfAbsent(citation.sourceId() + "|" + citation.article()
                            + "|" + citation.excerpt(), citation);
                }
            }
        }
        return deduplicated.values().stream().limit(properties.rag().maxExpandedQueries() * 4L).toList();
    }

    private List<LegalCitation> retrieveFromSelectedProvider(String query) {
        String provider = properties.rag().provider() == null
                ? "local"
                : properties.rag().provider().toLowerCase(Locale.ROOT);
        CloudLegalKnowledgeProvider cloud = cloudProvider.getIfAvailable();
        try {
            return switch (provider) {
                case "cloud" -> cloud == null ? localProvider.retrieve(query) : cloud.retrieve(query);
                case "hybrid" -> {
                    List<LegalCitation> combined = new ArrayList<>(localProvider.retrieve(query));
                    if (cloud != null) {
                        combined.addAll(cloud.retrieve(query));
                    }
                    yield combined;
                }
                default -> localProvider.retrieve(query);
            };
        } catch (Exception exception) {
            return localProvider.retrieve(query);
        }
    }

}
