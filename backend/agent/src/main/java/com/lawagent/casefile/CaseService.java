package com.lawagent.casefile;

import com.lawagent.auth.LawPrincipal;
import com.lawagent.audit.AuditService;
import com.lawagent.common.ApiException;
import com.lawagent.config.LawAgentProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class CaseService {

    private final CaseRepository caseRepository;
    private final LawAgentProperties properties;
    private final AuditService auditService;

    public CaseService(CaseRepository caseRepository, LawAgentProperties properties,
                       AuditService auditService) {
        this.caseRepository = caseRepository;
        this.properties = properties;
        this.auditService = auditService;
    }

    public List<CaseSummary> list(LawPrincipal principal) {
        return caseRepository.findAllByUser(principal.userId()).stream()
                .map(CaseSummary::from)
                .toList();
    }

    public LawCase getOwned(UUID caseId, LawPrincipal principal) {
        return caseRepository.findOwned(caseId, principal.userId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "CASE_NOT_FOUND", "案件不存在"));
    }

    @Transactional
    public LawCase create(LawPrincipal principal, CreateCaseRequest request) {
        LawCase created = caseRepository.create(principal.userId(), request.title().trim(),
                request.disputeType(), request.facts());
        auditService.record(principal, created.id(), "CASE_CREATED", java.util.Map.of());
        return created;
    }

    @Transactional
    public LawCase update(UUID caseId, LawPrincipal principal, UpdateCaseRequest request) {
        return caseRepository.update(caseId, principal.userId(), request.title(), request.facts(), request.status());
    }

    @Transactional
    public void delete(UUID caseId, LawPrincipal principal) {
        caseRepository.softDelete(caseId, principal.userId(), properties.softDeleteDays());
        auditService.record(principal, caseId, "CASE_SOFT_DELETED", java.util.Map.of());
    }

    public record CreateCaseRequest(
            @NotBlank @Size(max = 160) String title,
            @NotNull DisputeType disputeType,
            @Valid CaseFacts facts
    ) {
    }

    public record UpdateCaseRequest(
            @Size(max = 160) String title,
            @Valid CaseFacts facts,
            CaseStatus status
    ) {
    }

    public record CaseSummary(
            UUID id,
            String title,
            DisputeType disputeType,
            CaseStatus status,
            java.time.Instant updatedAt
    ) {
        public static CaseSummary from(LawCase lawCase) {
            return new CaseSummary(lawCase.id(), lawCase.title(), lawCase.disputeType(),
                    lawCase.status(), lawCase.updatedAt());
        }
    }
}
