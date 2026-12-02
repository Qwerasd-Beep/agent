package com.lawagent.agent;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lawagent.agent.model.LegalAgentState;
import com.lawagent.agent.model.LegalWorkflow;
import com.lawagent.agent.model.LegalWorkflowAction;
import com.lawagent.agent.model.LegalWorkflowStep;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Repository
public class LegalWorkflowRepository {

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public LegalWorkflowRepository(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    public LegalWorkflow create(UUID caseId, UUID userId, String goal, int maxSteps) {
        UUID id = UUID.randomUUID();
        Instant now = Instant.now();
        jdbcTemplate.update("""
                INSERT INTO law_workflows(id, case_id, user_id, goal, state, current_step,
                                          max_steps, result, started_at, updated_at)
                VALUES (?, ?, ?, ?, ?, 0, ?, '{}'::jsonb, ?, ?)
                """, id, caseId, userId, goal, LegalAgentState.RUNNING.name(), maxSteps,
                Timestamp.from(now), Timestamp.from(now));
        return new LegalWorkflow(id, caseId, userId, goal, LegalAgentState.RUNNING,
                0, maxSteps, Map.of(), null, now, now, null);
    }

    public void update(UUID id, LegalAgentState state, int currentStep,
                       Map<String, Object> result, String errorMessage, Instant finishedAt) {
        jdbcTemplate.update("""
                UPDATE law_workflows
                SET state = ?, current_step = ?, result = ?::jsonb,
                    error_message = ?, updated_at = ?, finished_at = ?
                WHERE id = ?
                """, state.name(), currentStep, write(result), errorMessage,
                Timestamp.from(Instant.now()), finishedAt == null ? null : Timestamp.from(finishedAt), id);
    }

    public void recordProgress(UUID id, int currentStep, Map<String, Object> result) {
        jdbcTemplate.update("""
                UPDATE law_workflows
                SET current_step = ?, result = ?::jsonb, updated_at = ?
                WHERE id = ?
                """, currentStep, write(result), Timestamp.from(Instant.now()), id);
    }

    public boolean pauseIfRunning(UUID id) {
        return jdbcTemplate.update("""
                UPDATE law_workflows
                SET state = ?, updated_at = ?
                WHERE id = ? AND state = ?
                """, LegalAgentState.PAUSED.name(), Timestamp.from(Instant.now()),
                id, LegalAgentState.RUNNING.name()) == 1;
    }

    public boolean resumeIfPaused(UUID id) {
        return jdbcTemplate.update("""
                UPDATE law_workflows
                SET state = ?, updated_at = ?
                WHERE id = ? AND state = ?
                """, LegalAgentState.RUNNING.name(), Timestamp.from(Instant.now()),
                id, LegalAgentState.PAUSED.name()) == 1;
    }

    public boolean completeIfRunning(UUID id, int currentStep, Map<String, Object> result) {
        Instant now = Instant.now();
        return jdbcTemplate.update("""
                UPDATE law_workflows
                SET state = ?, current_step = ?, result = ?::jsonb,
                    error_message = NULL, updated_at = ?, finished_at = ?
                WHERE id = ? AND state = ?
                """, LegalAgentState.COMPLETED.name(), currentStep, write(result),
                Timestamp.from(now), Timestamp.from(now), id,
                LegalAgentState.RUNNING.name()) == 1;
    }

    public Optional<LegalWorkflow> findOwned(UUID workflowId, UUID caseId, UUID userId) {
        return jdbcTemplate.query("""
                SELECT id, case_id, user_id, goal, state, current_step, max_steps, result,
                       error_message, started_at, updated_at, finished_at
                FROM law_workflows
                WHERE id = ? AND case_id = ? AND user_id = ?
                """, (resultSet, rowNum) -> new LegalWorkflow(
                        resultSet.getObject("id", UUID.class),
                        resultSet.getObject("case_id", UUID.class),
                        resultSet.getObject("user_id", UUID.class),
                        resultSet.getString("goal"),
                        LegalAgentState.valueOf(resultSet.getString("state")),
                        resultSet.getInt("current_step"),
                        resultSet.getInt("max_steps"),
                        read(resultSet.getString("result")),
                        resultSet.getString("error_message"),
                        resultSet.getTimestamp("started_at").toInstant(),
                        resultSet.getTimestamp("updated_at").toInstant(),
                        resultSet.getTimestamp("finished_at") == null
                                ? null : resultSet.getTimestamp("finished_at").toInstant()
                ), workflowId, caseId, userId).stream().findFirst();
    }

    public Optional<LegalWorkflow> findLatest(UUID caseId, UUID userId) {
        return jdbcTemplate.query("""
                SELECT id, case_id, user_id, goal, state, current_step, max_steps, result,
                       error_message, started_at, updated_at, finished_at
                FROM law_workflows
                WHERE case_id = ? AND user_id = ?
                ORDER BY started_at DESC
                LIMIT 1
                """, (resultSet, rowNum) -> new LegalWorkflow(
                resultSet.getObject("id", UUID.class),
                resultSet.getObject("case_id", UUID.class),
                resultSet.getObject("user_id", UUID.class),
                resultSet.getString("goal"),
                LegalAgentState.valueOf(resultSet.getString("state")),
                resultSet.getInt("current_step"),
                resultSet.getInt("max_steps"),
                read(resultSet.getString("result")),
                resultSet.getString("error_message"),
                resultSet.getTimestamp("started_at").toInstant(),
                resultSet.getTimestamp("updated_at").toInstant(),
                resultSet.getTimestamp("finished_at") == null
                        ? null : resultSet.getTimestamp("finished_at").toInstant()
        ), caseId, userId).stream().findFirst();
    }

    public void addStep(UUID workflowId, int stepNumber, LegalWorkflowAction action,
                        String status, Map<String, Object> input, Map<String, Object> output,
                        String errorMessage) {
        Instant now = Instant.now();
        jdbcTemplate.update("""
                INSERT INTO law_workflow_steps(id, workflow_id, step_number, action, status,
                                               input, output, error_message, started_at, finished_at)
                VALUES (?, ?, ?, ?, ?, ?::jsonb, ?::jsonb, ?, ?, ?)
                ON CONFLICT (workflow_id, step_number) DO UPDATE
                SET action = ?, status = ?, input = ?::jsonb, output = ?::jsonb,
                    error_message = ?, finished_at = ?
                """, UUID.randomUUID(), workflowId, stepNumber, action.name(), status,
                write(input), write(output), errorMessage, Timestamp.from(now), Timestamp.from(now),
                action.name(), status, write(input), write(output), errorMessage, Timestamp.from(now));
    }

    public List<LegalWorkflowStep> steps(UUID workflowId) {
        return jdbcTemplate.query("""
                SELECT id, workflow_id, step_number, action, status, input, output,
                       error_message, started_at, finished_at
                FROM law_workflow_steps WHERE workflow_id = ? ORDER BY step_number
                """, (resultSet, rowNum) -> new LegalWorkflowStep(
                        resultSet.getObject("id", UUID.class),
                        resultSet.getObject("workflow_id", UUID.class),
                        resultSet.getInt("step_number"),
                        LegalWorkflowAction.valueOf(resultSet.getString("action")),
                        resultSet.getString("status"),
                        read(resultSet.getString("input")),
                        read(resultSet.getString("output")),
                        resultSet.getString("error_message"),
                        resultSet.getTimestamp("started_at").toInstant(),
                        resultSet.getTimestamp("finished_at") == null
                                ? null : resultSet.getTimestamp("finished_at").toInstant()
                ), workflowId);
    }

    private String write(Map<String, Object> value) {
        try {
            return objectMapper.writeValueAsString(value == null ? Map.of() : value);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("工作流数据序列化失败", exception);
        }
    }

    private Map<String, Object> read(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<>() {
            });
        } catch (JsonProcessingException exception) {
            return Map.of();
        }
    }
}
