package com.lawagent.knowledge;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.dao.EmptyResultDataAccessException;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class LegalKnowledgeRepository {

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public LegalKnowledgeRepository(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    public long sourceCount() {
        Long count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM law_sources", Long.class);
        return count == null ? 0 : count;
    }

    public long knowledgeCount() {
        Long count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM law_knowledge", Long.class);
        return count == null ? 0 : count;
    }

    public void saveSource(LegalSourceRecord source, String versionHash) {
        saveSource(source, versionHash, true, true);
    }

    public void saveSource(LegalSourceRecord source, String versionHash,
                           boolean reviewed, boolean seedCorpus) {
        LocalDate effectiveAt = parseDate(source.effectiveAt());
        LocalDate effectiveTo = parseDate(source.effectiveTo());
        jdbcTemplate.update("""
                INSERT INTO law_sources(id, title, document_number, issuer, jurisdiction,
                                        article, excerpt, official_url, effective_at,
                                        version_hash, reviewed, source_level, topics, region,
                                        effective_to, review_status, parent_source_id, chunk_index,
                                        seed_corpus)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (id) DO UPDATE SET
                    title = EXCLUDED.title,
                    document_number = EXCLUDED.document_number,
                    issuer = EXCLUDED.issuer,
                    jurisdiction = EXCLUDED.jurisdiction,
                    article = EXCLUDED.article,
                    excerpt = EXCLUDED.excerpt,
                    official_url = EXCLUDED.official_url,
                    effective_at = EXCLUDED.effective_at,
                    version_hash = EXCLUDED.version_hash,
                    reviewed = EXCLUDED.reviewed,
                    source_level = EXCLUDED.source_level,
                    topics = EXCLUDED.topics,
                    region = EXCLUDED.region,
                    effective_to = EXCLUDED.effective_to,
                    review_status = EXCLUDED.review_status,
                    parent_source_id = EXCLUDED.parent_source_id,
                    chunk_index = EXCLUDED.chunk_index,
                    seed_corpus = EXCLUDED.seed_corpus
                """, UUID.nameUUIDFromBytes(source.id().getBytes(java.nio.charset.StandardCharsets.UTF_8)),
                source.title(), source.documentNumber(), source.issuer(),
                source.jurisdiction(), source.article(), source.excerpt(), source.officialUrl(),
                effectiveAt, versionHash, reviewed, source.sourceLevel(),
                writeTopics(source.topics()), source.region(), effectiveTo,
                source.reviewStatus(),
                source.parentSourceId() == null || source.parentSourceId().isBlank()
                        ? null
                        : UUID.nameUUIDFromBytes(source.parentSourceId()
                                .getBytes(java.nio.charset.StandardCharsets.UTF_8)),
                source.chunkIndex(), seedCorpus);
    }

    public int seedVersion(String name) {
        try {
            Integer version = jdbcTemplate.queryForObject("""
                    SELECT version FROM law_knowledge_seed_versions WHERE name = ?
                    """, Integer.class, name);
            return version == null ? 0 : version;
        } catch (EmptyResultDataAccessException exception) {
            return 0;
        }
    }

    public void markSeedVersion(String name, int version) {
        jdbcTemplate.update("""
                INSERT INTO law_knowledge_seed_versions(name, version, applied_at)
                VALUES (?, ?, CURRENT_TIMESTAMP)
                ON CONFLICT (name) DO UPDATE
                SET version = EXCLUDED.version, applied_at = EXCLUDED.applied_at
                """, name, version);
    }

    public void clearKnowledgeVectors() {
        jdbcTemplate.update("DELETE FROM law_knowledge");
    }

    public void updateReviewStatus(String sourceId, boolean approved, String reviewStatus) {
        int updated = jdbcTemplate.update("""
                UPDATE law_sources
                SET reviewed = ?, review_status = ?
                WHERE id = ?
                """, approved, reviewStatus, stableId(sourceId));
        if (updated == 0) {
            throw new IllegalArgumentException("法规来源不存在");
        }
    }

    public Optional<LegalSourceRecord> findReviewedById(String sourceId) {
        return findById(sourceId).filter(source -> "REVIEWED".equalsIgnoreCase(source.reviewStatus()));
    }

    public Optional<LegalSourceRecord> findById(String sourceId) {
        if (sourceId == null || sourceId.isBlank()) {
            return Optional.empty();
        }
        return jdbcTemplate.query("""
                SELECT id, title, document_number, issuer, jurisdiction, article, excerpt,
                       official_url, effective_at, source_level, topics, region, effective_to,
                       review_status, parent_source_id, chunk_index
                FROM law_sources
                WHERE id = ?
                ORDER BY chunk_index
                LIMIT 1
                """, (resultSet, rowNum) -> mapSource(resultSet),
                stableId(sourceId)).stream().findFirst();
    }

    public List<LegalSourceRecord> findReviewedByArticle(String article, int limit) {
        String normalized = article == null ? "" : article.trim();
        int safeLimit = Math.max(1, Math.min(limit, 20));
        return jdbcTemplate.query("""
                SELECT id, title, document_number, issuer, jurisdiction, article, excerpt,
                       official_url, effective_at, source_level, topics, region, effective_to,
                       review_status, parent_source_id, chunk_index
                FROM law_sources
                WHERE reviewed = TRUE AND article = ?
                ORDER BY effective_at DESC NULLS LAST, created_at DESC
                LIMIT ?
                """, (resultSet, rowNum) -> mapSource(resultSet), normalized, safeLimit);
    }

    private LocalDate parseDate(String value) {
        return value == null || value.isBlank() ? null : LocalDate.parse(value);
    }

    private String writeTopics(java.util.List<String> topics) {
        try {
            return objectMapper.writeValueAsString(topics == null ? java.util.List.of() : topics);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("法规主题序列化失败", exception);
        }
    }

    private LegalSourceRecord mapSource(java.sql.ResultSet resultSet)
            throws java.sql.SQLException {
        UUID parentId = resultSet.getObject("parent_source_id", UUID.class);
        return new LegalSourceRecord(
                resultSet.getObject("id", UUID.class).toString(),
                resultSet.getString("title"),
                resultSet.getString("document_number"),
                resultSet.getString("issuer"),
                resultSet.getString("jurisdiction"),
                resultSet.getString("article"),
                resultSet.getString("excerpt"),
                resultSet.getString("official_url"),
                resultSet.getObject("effective_at", LocalDate.class) == null
                        ? null : resultSet.getObject("effective_at", LocalDate.class).toString(),
                resultSet.getString("source_level"),
                readTopics(resultSet.getString("topics")),
                resultSet.getString("region"),
                resultSet.getObject("effective_to", LocalDate.class) == null
                        ? null : resultSet.getObject("effective_to", LocalDate.class).toString(),
                resultSet.getString("review_status"),
                parentId == null ? resultSet.getObject("id", UUID.class).toString()
                        : parentId.toString(),
                resultSet.getInt("chunk_index")
        );
    }

    private List<String> readTopics(String json) {
        try {
            return objectMapper.readValue(json, new com.fasterxml.jackson.core.type.TypeReference<>() {
            });
        } catch (JsonProcessingException exception) {
            return List.of();
        }
    }

    private UUID stableId(String value) {
        return UUID.nameUUIDFromBytes(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
}
