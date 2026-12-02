package com.lawagent.rag;

import com.lawagent.config.LegalFeatureProperties;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class LegalQueryComponentsTest {

    @Test
    void queryRewriteShouldFallBackToOriginalOnModelFailure() {
        ChatModel chatModel = mock(ChatModel.class);
        when(chatModel.call(any(Prompt.class))).thenThrow(new IllegalStateException("offline"));
        LegalQueryRewriter rewriter = new LegalQueryRewriter(chatModel);

        assertEquals("原问题", rewriter.rewrite("原问题"));
    }

    @Test
    void multiQueryShouldFallBackToOriginalOnModelFailure() {
        ChatModel chatModel = mock(ChatModel.class);
        when(chatModel.call(any(Prompt.class))).thenThrow(new IllegalStateException("offline"));
        LegalMultiQueryExpander expander = new LegalMultiQueryExpander(chatModel, properties());

        assertEquals(List.of("原问题"), expander.expand("原问题"));
    }

    private LegalFeatureProperties properties() {
        return new LegalFeatureProperties(
                new LegalFeatureProperties.Agent(true, 8),
                new LegalFeatureProperties.Rag(true, true, 3, "local",
                        new LegalFeatureProperties.Cloud(false, ""), 4000),
                new LegalFeatureProperties.Mcp(false, List.of(), List.of()),
                new LegalFeatureProperties.OfficialSources(List.of("www.gov.cn"), 1024, 1000));
    }
}
