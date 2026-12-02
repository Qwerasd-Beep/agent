package com.lawagent.knowledge;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lawagent.config.LawAgentProperties;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.List;

@Component
public class LegalKnowledgeSeeder implements ApplicationRunner {

    private static final String SEED_NAME = "reviewed-legal-corpus";
    private static final int SEED_VERSION = 2;

    private final LegalKnowledgeRepository knowledgeRepository;
    private final ObjectMapper objectMapper;
    private final LawAgentProperties properties;
    private final LegalMetadataEnricher metadataEnricher;
    private final LegalKnowledgeIndexer knowledgeIndexer;

    public LegalKnowledgeSeeder(LegalKnowledgeRepository knowledgeRepository,
                                ObjectMapper objectMapper,
                                LawAgentProperties properties,
                                LegalMetadataEnricher metadataEnricher,
                                LegalKnowledgeIndexer knowledgeIndexer) {
        this.knowledgeRepository = knowledgeRepository;
        this.objectMapper = objectMapper;
        this.properties = properties;
        this.metadataEnricher = metadataEnricher;
        this.knowledgeIndexer = knowledgeIndexer;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        if (!properties.knowledge().seedOnStartup()) {
            return;
        }
        long knowledgeCount = knowledgeRepository.knowledgeCount();
        int seedVersion = knowledgeRepository.seedVersion(SEED_NAME);
        if (seedVersion >= SEED_VERSION && knowledgeCount > 0) {
            return;
        }
        if (seedVersion < SEED_VERSION && knowledgeCount > 0) {
            knowledgeRepository.clearKnowledgeVectors();
        }
        ClassPathResource resource = new ClassPathResource("legal-corpus/seed-sources.json");
        List<LegalSourceRecord> sources = objectMapper.readValue(resource.getInputStream(),
                new TypeReference<>() {
                });
        for (LegalSourceRecord source : sources) {
            LegalSourceRecord enriched = metadataEnricher.enrich(source);
            String hash = sha256(enriched.excerpt());
            knowledgeRepository.saveSource(enriched, hash, true, true);
            knowledgeIndexer.index(enriched);
        }
        knowledgeRepository.markSeedVersion(SEED_NAME, SEED_VERSION);
    }

    private String sha256(String text) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(text.getBytes(StandardCharsets.UTF_8)));
    }

}
