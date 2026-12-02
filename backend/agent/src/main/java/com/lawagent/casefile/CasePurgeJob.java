package com.lawagent.casefile;

import com.lawagent.material.FileStorageService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Component
public class CasePurgeJob {

    private final JdbcTemplate jdbcTemplate;
    private final FileStorageService storageService;

    public CasePurgeJob(JdbcTemplate jdbcTemplate, FileStorageService storageService) {
        this.jdbcTemplate = jdbcTemplate;
        this.storageService = storageService;
    }

    @Scheduled(cron = "0 30 3 * * *", zone = "Asia/Shanghai")
    @Transactional
    public void purgeExpiredCases() {
        List<UUID> caseIds = jdbcTemplate.queryForList("""
                SELECT id FROM law_cases
                WHERE deleted_at IS NOT NULL AND purge_after <= ?
                """, UUID.class, Timestamp.from(Instant.now()));
        for (UUID caseId : caseIds) {
            List<String> paths = new ArrayList<>();
            paths.addAll(jdbcTemplate.queryForList(
                    "SELECT storage_path FROM law_materials WHERE case_id = ?", String.class, caseId));
            paths.addAll(jdbcTemplate.queryForList(
                    "SELECT docx_path FROM law_documents WHERE case_id = ?", String.class, caseId));
            paths.addAll(jdbcTemplate.queryForList(
                    "SELECT pdf_path FROM law_documents WHERE case_id = ?", String.class, caseId));
            jdbcTemplate.update("DELETE FROM law_audit_events WHERE case_id = ?", caseId);
            jdbcTemplate.update("DELETE FROM law_cases WHERE id = ?", caseId);
            paths.forEach(storageService::delete);
        }
    }
}
