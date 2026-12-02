package com.lawagent.knowledge;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

@Component
public class LegalMarkdownSourceLoader {

    private final ResourcePatternResolver resourcePatternResolver;
    private final ObjectMapper objectMapper;

    public LegalMarkdownSourceLoader(ResourcePatternResolver resourcePatternResolver,
                                     ObjectMapper objectMapper) {
        this.resourcePatternResolver = resourcePatternResolver;
        this.objectMapper = objectMapper;
    }

    public List<LegalSourceRecord> load(String locationPattern) throws IOException {
        Resource[] resources = resourcePatternResolver.getResources(locationPattern);
        List<LegalSourceRecord> records = new ArrayList<>();
        for (Resource resource : resources) {
            String content = resource.getContentAsString(StandardCharsets.UTF_8);
            records.add(parse(resource.getFilename(), content));
        }
        return records;
    }

    private LegalSourceRecord parse(String fileName, String content) throws IOException {
        String text = content == null ? "" : content;
        int start = text.indexOf("---\n");
        int end = start < 0 ? -1 : text.indexOf("\n---", start + 4);
        if (start == 0 && end > 0) {
            String metadata = text.substring(start + 4, end);
            String excerpt = text.substring(end + 4).trim();
            LegalSourceRecord source = objectMapper.readValue(metadata, LegalSourceRecord.class);
            return new LegalSourceRecord(source.id(), source.title(), source.documentNumber(),
                    source.issuer(), source.jurisdiction(), source.article(), excerpt,
                    source.officialUrl(), source.effectiveAt());
        }
        return new LegalSourceRecord(fileName, fileName, "", "待审核", "中国大陆",
                fileName, text.trim(), "", "");
    }
}
