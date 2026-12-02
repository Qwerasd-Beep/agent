package com.lawagent.rag;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.rag.Query;
import org.springframework.ai.rag.preretrieval.query.transformation.QueryTransformer;
import org.springframework.ai.rag.preretrieval.query.transformation.RewriteQueryTransformer;
import org.springframework.stereotype.Component;

@Component
public class LegalQueryRewriter {

    private final QueryTransformer transformer;

    public LegalQueryRewriter(ChatModel chatModel) {
        this.transformer = RewriteQueryTransformer.builder()
                .chatClientBuilder(ChatClient.builder(chatModel))
                .targetSearchSystem("中国大陆权威法律法规检索")
                .build();
    }

    public String rewrite(String query) {
        try {
            String rewritten = transformer.transform(new Query(query)).text();
            return rewritten == null || rewritten.isBlank() ? query : rewritten;
        } catch (Exception exception) {
            return query;
        }
    }
}
