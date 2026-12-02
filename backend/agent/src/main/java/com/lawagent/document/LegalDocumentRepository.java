package com.lawagent.document;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class LegalDocumentRepository {

    private static final RowMapper<LegalDocument> MAPPER = (resultSet, rowNum) -> new LegalDocument(
            resultSet.getObject("id", UUID.class),
            resultSet.getObject("case_id", UUID.class),
            LegalTemplateType.valueOf(resultSet.getString("template_type")),
            resultSet.getString("title"),
            resultSet.getString("content"),
            resultSet.getInt("version"),
            resultSet.getTimestamp("created_at").toInstant()
    );

    private final JdbcTemplate jdbcTemplate;

    public LegalDocumentRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public int nextVersion(UUID caseId) {
        Integer version = jdbcTemplate.queryForObject("""
                SELECT COALESCE(MAX(version), 0) + 1 FROM law_documents WHERE case_id = ?
                """, Integer.class, caseId);
        return version == null ? 1 : version;
    }

    public LegalDocument create(UUID id, UUID caseId, LegalTemplateType type, String title, String content,
                                String docxPath, String pdfPath, int version) {
        Instant now = Instant.now();
        jdbcTemplate.update("""
                INSERT INTO law_documents(id, case_id, template_type, title, content,
                                          docx_path, pdf_path, version, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, id, caseId, type.name(), title, content, docxPath, pdfPath,
                version, Timestamp.from(now));
        return new LegalDocument(id, caseId, type, title, content, version, now);
    }

    public List<LegalDocument> list(UUID caseId) {
        return jdbcTemplate.query("""
                SELECT id, case_id, template_type, title, content, version, created_at
                FROM law_documents WHERE case_id = ? ORDER BY created_at DESC
                """, MAPPER, caseId);
    }

    public Optional<StoredDocument> findStored(UUID caseId, UUID documentId) {
        return jdbcTemplate.query("""
                SELECT id, case_id, template_type, title, content, version, created_at, docx_path, pdf_path
                FROM law_documents WHERE case_id = ? AND id = ?
                """, (resultSet, rowNum) -> new StoredDocument(
                        new LegalDocument(
                                resultSet.getObject("id", UUID.class),
                                resultSet.getObject("case_id", UUID.class),
                                LegalTemplateType.valueOf(resultSet.getString("template_type")),
                                resultSet.getString("title"),
                                resultSet.getString("content"),
                                resultSet.getInt("version"),
                                resultSet.getTimestamp("created_at").toInstant()),
                        resultSet.getString("docx_path"),
                        resultSet.getString("pdf_path")), caseId, documentId)
                .stream().findFirst();
    }

    public record StoredDocument(LegalDocument document, String docxPath, String pdfPath) {
    }
}
