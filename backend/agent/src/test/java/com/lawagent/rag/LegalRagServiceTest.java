package com.lawagent.rag;

import com.lawagent.config.LegalFeatureProperties;
import com.lawagent.knowledge.LegalCitation;
import com.lawagent.knowledge.LegalCitationPolicy;
import com.lawagent.knowledge.provider.CloudLegalKnowledgeProvider;
import com.lawagent.knowledge.provider.LocalLegalKnowledgeProvider;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class LegalRagServiceTest {

    @Test
    void shouldFallBackToLocalProviderAndDeduplicateResults() {
        LegalQueryRewriter rewriter = mock(LegalQueryRewriter.class);
        LegalMultiQueryExpander expander = mock(LegalMultiQueryExpander.class);
        LocalLegalKnowledgeProvider local = mock(LocalLegalKnowledgeProvider.class);
        CloudLegalKnowledgeProvider cloud = mock(CloudLegalKnowledgeProvider.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<CloudLegalKnowledgeProvider> cloudProvider = mock(ObjectProvider.class);
        LegalCitation citation = new LegalCitation("civil-509", "民法典", "主席令",
                "第五百零九条", "应按约定履行。", "https://www.gov.cn/test",
                "2021-01-01", "LAW", null, "REVIEWED");

        when(rewriter.rewrite("原问题")).thenReturn("规范检索词");
        when(expander.expand("规范检索词")).thenReturn(List.of("规范检索词", "同义检索词"));
        when(cloudProvider.getIfAvailable()).thenReturn(cloud);
        when(local.retrieve("规范检索词")).thenReturn(List.of(citation));
        when(local.retrieve("同义检索词")).thenReturn(List.of(citation));
        when(local.retrieve("原问题")).thenReturn(List.of(citation));
        when(cloud.retrieve("规范检索词")).thenThrow(new IllegalStateException("cloud offline"));

        LegalRagService service = new LegalRagService(properties("hybrid"), rewriter,
                expander, local, cloudProvider, new LegalCitationPolicy());

        List<LegalCitation> result = service.retrieve("原问题");

        assertEquals(1, result.size());
        assertEquals("civil-509", result.get(0).sourceId());
    }

    private LegalFeatureProperties properties(String provider) {
        return new LegalFeatureProperties(
                new LegalFeatureProperties.Agent(true, 8),
                new LegalFeatureProperties.Rag(true, true, 3, provider,
                        new LegalFeatureProperties.Cloud(true, "index"), 4000),
                new LegalFeatureProperties.Mcp(false, List.of(), List.of()),
                new LegalFeatureProperties.OfficialSources(List.of("www.gov.cn"), 1024, 1000));
    }
}
