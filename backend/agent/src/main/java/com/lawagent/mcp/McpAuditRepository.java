package com.lawagent.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Map;
import java.util.UUID;

@Repository
public class McpAuditRepository {

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public McpAuditRepository(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    public void record(UUID userId, UUID caseId, String serverName, String toolName,
                       String status, Map<String, Object> metadata) {
        try {
            jdbcTemplate.update("""
                    INSERT INTO law_mcp_audit_events(
                        id, user_id, case_id, server_name, tool_name, status, metadata)
                    VALUES (?, ?, ?, ?, ?, ?, ?::jsonb)
                    """, UUID.randomUUID(), userId, caseId, serverName, toolName, status,
                    objectMapper.writeValueAsString(metadata == null ? Map.of() : metadata));
        } catch (Exception ignored) {
            // MCP audit must not leak data or break the user-facing legal response.
        }
    }
}
