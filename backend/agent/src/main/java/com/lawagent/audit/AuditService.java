package com.lawagent.audit;

import com.lawagent.auth.LawPrincipal;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;

@Service
public class AuditService {

    private final JdbcTemplate jdbcTemplate;
    private final com.fasterxml.jackson.databind.ObjectMapper objectMapper;

    public AuditService(JdbcTemplate jdbcTemplate,
                        com.fasterxml.jackson.databind.ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(LawPrincipal principal, UUID caseId, String action, Map<String, Object> metadata) {
        try {
            jdbcTemplate.update("""
                    INSERT INTO law_audit_events(id, user_id, case_id, action, metadata)
                    VALUES (?, ?, ?, ?, ?::jsonb)
                    """, UUID.randomUUID(), principal == null ? null : principal.userId(),
                    caseId, action, objectMapper.writeValueAsString(metadata == null ? Map.of() : metadata));
        } catch (Exception ignored) {
            // Audit failure must not reveal or block the user-facing operation.
        }
    }
}
