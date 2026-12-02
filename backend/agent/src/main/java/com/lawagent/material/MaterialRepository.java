package com.lawagent.material;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class MaterialRepository {

    private static final RowMapper<CaseMaterial> MAPPER = (resultSet, rowNum) -> new CaseMaterial(
            resultSet.getObject("id", UUID.class),
            resultSet.getObject("case_id", UUID.class),
            resultSet.getString("original_name"),
            resultSet.getString("content_type"),
            resultSet.getLong("size_bytes"),
            resultSet.getString("extracted_text"),
            resultSet.getTimestamp("created_at").toInstant()
    );

    private final JdbcTemplate jdbcTemplate;

    public MaterialRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public CaseMaterial create(UUID caseId, String originalName, String contentType,
                               long sizeBytes, String storagePath, String extractedText) {
        UUID id = UUID.randomUUID();
        Instant now = Instant.now();
        jdbcTemplate.update("""
                INSERT INTO law_materials(id, case_id, original_name, content_type, size_bytes,
                                          storage_path, extracted_text, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, id, caseId, originalName, contentType, sizeBytes, storagePath,
                extractedText, Timestamp.from(now));
        return new CaseMaterial(id, caseId, originalName, contentType, sizeBytes, extractedText, now);
    }

    public List<CaseMaterial> list(UUID caseId) {
        return jdbcTemplate.query("""
                SELECT id, case_id, original_name, content_type, size_bytes, extracted_text, created_at
                FROM law_materials WHERE case_id = ? ORDER BY created_at DESC
                """, MAPPER, caseId);
    }

    public Optional<StoredMaterial> findStored(UUID id, UUID caseId) {
        List<StoredMaterial> materials = jdbcTemplate.query("""
                SELECT id, case_id, original_name, content_type, size_bytes, extracted_text,
                       created_at, storage_path
                FROM law_materials WHERE id = ? AND case_id = ?
                """, (resultSet, rowNum) -> new StoredMaterial(
                        new CaseMaterial(
                                resultSet.getObject("id", UUID.class),
                                resultSet.getObject("case_id", UUID.class),
                                resultSet.getString("original_name"),
                                resultSet.getString("content_type"),
                                resultSet.getLong("size_bytes"),
                                resultSet.getString("extracted_text"),
                                resultSet.getTimestamp("created_at").toInstant()),
                        resultSet.getString("storage_path")), id, caseId);
        return materials.stream().findFirst();
    }

    public void deleteAllForCase(UUID caseId) {
        jdbcTemplate.update("DELETE FROM law_materials WHERE case_id = ?", caseId);
    }

    public record StoredMaterial(CaseMaterial material, String storagePath) {
    }
}
