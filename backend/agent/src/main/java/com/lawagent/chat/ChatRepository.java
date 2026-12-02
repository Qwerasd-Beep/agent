package com.lawagent.chat;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lawagent.knowledge.LegalCitation;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Repository
public class ChatRepository {

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public ChatRepository(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    public CaseMessage add(UUID caseId, String role, String content, List<LegalCitation> citations) {
        UUID id = UUID.randomUUID();
        Instant now = Instant.now();
        jdbcTemplate.update("""
                INSERT INTO law_messages(id, case_id, role, content, citations, created_at)
                VALUES (?, ?, ?, ?, ?::jsonb, ?)
                """, id, caseId, role, content, writeCitations(citations), Timestamp.from(now));
        return new CaseMessage(id, caseId, role, content, citations, now);
    }

    public List<CaseMessage> recent(UUID caseId, int limit) {
        List<CaseMessage> newestFirst = jdbcTemplate.query("""
                SELECT id, case_id, role, content, citations, created_at
                FROM law_messages
                WHERE case_id = ?
                ORDER BY created_at DESC
                LIMIT ?
                """, (resultSet, rowNum) -> new CaseMessage(
                        resultSet.getObject("id", UUID.class),
                        resultSet.getObject("case_id", UUID.class),
                        resultSet.getString("role"),
                        resultSet.getString("content"),
                        readCitations(resultSet.getString("citations")),
                        resultSet.getTimestamp("created_at").toInstant()
                ), caseId, limit);
        List<CaseMessage> chronological = new ArrayList<>(newestFirst);
        chronological.sort(Comparator.comparing(CaseMessage::createdAt));
        return chronological;
    }

    public List<CaseMessage> list(UUID caseId) {
        return jdbcTemplate.query("""
                SELECT id, case_id, role, content, citations, created_at
                FROM law_messages WHERE case_id = ? ORDER BY created_at
                """, (resultSet, rowNum) -> new CaseMessage(
                        resultSet.getObject("id", UUID.class),
                        resultSet.getObject("case_id", UUID.class),
                        resultSet.getString("role"),
                        resultSet.getString("content"),
                        readCitations(resultSet.getString("citations")),
                        resultSet.getTimestamp("created_at").toInstant()
                ), caseId);
    }

    public String latestAssistantContent(UUID caseId) {
        List<String> content = jdbcTemplate.query("""
                SELECT content FROM law_messages
                WHERE case_id = ? AND role = 'ASSISTANT'
                ORDER BY created_at DESC LIMIT 1
                """, (resultSet, rowNum) -> resultSet.getString("content"), caseId);
        return content.stream().findFirst().orElse("");
    }

    private String writeCitations(List<LegalCitation> citations) {
        try {
            return objectMapper.writeValueAsString(citations == null ? List.of() : citations);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("引用序列化失败", exception);
        }
    }

    private List<LegalCitation> readCitations(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<>() {
            });
        } catch (JsonProcessingException exception) {
            return List.of();
        }
    }
}
