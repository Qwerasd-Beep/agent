package com.lawagent.knowledge;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LegalMarkdownSourceLoaderTest {

    @Test
    void shouldLoadFrontmatterAndExcerptFromMarkdown() throws Exception {
        LegalMarkdownSourceLoader loader = new LegalMarkdownSourceLoader(
                new PathMatchingResourcePatternResolver(), new ObjectMapper());

        List<LegalSourceRecord> records = loader.load(
                "classpath:legal-corpus/loader-sample.md");

        assertEquals(1, records.size());
        LegalSourceRecord record = records.get(0);
        assertEquals("sample-509", record.id());
        assertEquals("中华人民共和国民法典", record.title());
        assertEquals("第五百零九条", record.article());
        assertTrue(record.excerpt().contains("全面履行"));
    }
}
