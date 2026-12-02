package com.lawagent.rag;

import com.lawagent.config.LegalFeatureProperties;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.rag.Query;
import org.springframework.ai.rag.preretrieval.query.expansion.MultiQueryExpander;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class LegalMultiQueryExpander {

    private final MultiQueryExpander expander;
    private final LegalFeatureProperties properties;

    public LegalMultiQueryExpander(ChatModel chatModel, LegalFeatureProperties properties) {
        this.properties = properties;
        this.expander = MultiQueryExpander.builder()
                .chatClientBuilder(ChatClient.builder(chatModel))
                .includeOriginal(true)
                .numberOfQueries(Math.max(1, properties.rag().maxExpandedQueries()))
                .build();
    }

    public List<String> expand(String query) {
        if (!properties.rag().multiQueryEnabled()) {
            return List.of(query);
        }
        try {
            List<String> queries = expander.expand(new Query(query)).stream()
                    .map(Query::text)
                    .filter(text -> text != null && !text.isBlank())
                    .distinct()
                    .limit(properties.rag().maxExpandedQueries())
                    .toList();
            return queries.isEmpty() ? List.of(query) : queries;
        } catch (Exception exception) {
            return List.of(query);
        }
    }
}
