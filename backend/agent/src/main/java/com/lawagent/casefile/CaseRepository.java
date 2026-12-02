package com.lawagent.casefile;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lawagent.common.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class CaseRepository {

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;
    private final RowMapper<LawCase> rowMapper;

    public CaseRepository(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
        this.rowMapper = (resultSet, rowNum) -> new LawCase(
                resultSet.getObject("id", UUID.class),
                resultSet.getObject("user_id", UUID.class),
                resultSet.getString("title"),
                DisputeType.valueOf(resultSet.getString("dispute_type")),
                CaseStatus.valueOf(resultSet.getString("status")),
                readFacts(resultSet.getString("facts")),
                resultSet.getTimestamp("created_at").toInstant(),
                resultSet.getTimestamp("updated_at").toInstant()
        );
    }

    public LawCase create(UUID userId, String title, DisputeType type, CaseFacts facts) {
        UUID id = UUID.randomUUID();
        Instant now = Instant.now();
        jdbcTemplate.update("""
                INSERT INTO law_cases(id, user_id, title, dispute_type, status, facts, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?::jsonb, ?, ?)
                """, id, userId, title, type.name(), CaseStatus.DRAFT.name(), writeFacts(facts),
                Timestamp.from(now), Timestamp.from(now));
        return new LawCase(id, userId, title, type, CaseStatus.DRAFT, facts, now, now);
    }

    public List<LawCase> findAllByUser(UUID userId) {
        return jdbcTemplate.query("""
                SELECT id, user_id, title, dispute_type, status, facts, created_at, updated_at
                FROM law_cases
                WHERE user_id = ? AND deleted_at IS NULL
                ORDER BY updated_at DESC
                """, rowMapper, userId);
    }

    public Optional<LawCase> findOwned(UUID id, UUID userId) {
        List<LawCase> cases = jdbcTemplate.query("""
                SELECT id, user_id, title, dispute_type, status, facts, created_at, updated_at
                FROM law_cases
                WHERE id = ? AND user_id = ? AND deleted_at IS NULL
                """, rowMapper, id, userId);
        return cases.stream().findFirst();
    }

    public LawCase update(UUID id, UUID userId, String title, CaseFacts facts, CaseStatus status) {
        Instant now = Instant.now();
        int updated = jdbcTemplate.update("""
                UPDATE law_cases
                SET title = COALESCE(?, title),
                    facts = COALESCE(?::jsonb, facts),
                    status = COALESCE(?, status),
                    updated_at = ?
                WHERE id = ? AND user_id = ? AND deleted_at IS NULL
                """, title, facts == null ? null : writeFacts(facts),
                status == null ? null : status.name(), Timestamp.from(now), id, userId);
        if (updated == 0) {
            throw new ApiException(HttpStatus.NOT_FOUND, "CASE_NOT_FOUND", "案件不存在");
        }
        return findOwned(id, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "CASE_NOT_FOUND", "案件不存在"));
    }

    public void softDelete(UUID id, UUID userId, int retentionDays) {
        Instant now = Instant.now();
        int updated = jdbcTemplate.update("""
                UPDATE law_cases
                SET deleted_at = ?, purge_after = ?, updated_at = ?
                WHERE id = ? AND user_id = ? AND deleted_at IS NULL
                """, Timestamp.from(now), Timestamp.from(now.plusSeconds(retentionDays * 86400L)),
                Timestamp.from(now), id, userId);
        if (updated == 0) {
            throw new ApiException(HttpStatus.NOT_FOUND, "CASE_NOT_FOUND", "案件不存在");
        }
    }

    private String writeFacts(CaseFacts facts) {
        try {
            return objectMapper.writeValueAsString(facts == null ? new CaseFacts(
                    null, null, null, null, null, null, null, null) : facts);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("案件事实序列化失败", exception);
        }
    }

    private CaseFacts readFacts(String json) {
        try {
            return objectMapper.readValue(json, CaseFacts.class);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("案件事实反序列化失败", exception);
        }
    }
}
