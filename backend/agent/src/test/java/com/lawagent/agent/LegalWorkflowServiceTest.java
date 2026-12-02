package com.lawagent.agent;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lawagent.agent.model.LegalAgentState;
import com.lawagent.agent.model.LegalWorkflow;
import com.lawagent.agent.model.LegalWorkflowAction;
import com.lawagent.auth.LawPrincipal;
import com.lawagent.auth.UserAccount;
import com.lawagent.audit.AuditService;
import com.lawagent.casefile.CaseFacts;
import com.lawagent.casefile.CaseService;
import com.lawagent.casefile.CaseStatus;
import com.lawagent.casefile.DisputeType;
import com.lawagent.casefile.LawCase;
import com.lawagent.chat.LegalAnalysis;
import com.lawagent.chat.LegalChatResult;
import com.lawagent.common.ApiException;
import com.lawagent.config.LegalFeatureProperties;
import com.lawagent.knowledge.LegalCitation;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class LegalWorkflowServiceTest {

    @Test
    void shouldPersistEachStepAndReturnWorkflowId() {
        Fixture fixture = fixture();
        when(fixture.agent.assessFacts(fixture.lawCase)).thenReturn("事实完整");
        when(fixture.agent.analyze(any(LegalWorkflowAgent.UUIDHolder.class),
                eq(fixture.principal), eq("分析合同责任")))
                .thenReturn(fixture.chatResult);
        when(fixture.agent.buildEvidenceChecklist(fixture.lawCase)).thenReturn("证据清单");
        when(fixture.repository.findOwned(
                fixture.workflow.id(), fixture.caseId, fixture.principal.userId()))
                .thenReturn(Optional.of(fixture.workflow));
        when(fixture.repository.completeIfRunning(
                eq(fixture.workflow.id()), eq(4), anyMap())).thenReturn(true);

        LegalWorkflowResult result = fixture.service.start(
                fixture.caseId, fixture.principal, "分析合同责任");

        assertEquals(fixture.workflow.id(), result.workflowId());
        verify(fixture.repository).addStep(eq(fixture.workflow.id()), eq(1),
                eq(LegalWorkflowAction.ASSESS_FACTS), anyString(), anyMap(), anyMap(), isNull());
        verify(fixture.repository).addStep(eq(fixture.workflow.id()), eq(4),
                eq(LegalWorkflowAction.FINISH), anyString(), anyMap(), anyMap(), isNull());
        verify(fixture.repository).recordProgress(
                eq(fixture.workflow.id()), eq(1), anyMap());
        verify(fixture.repository).recordProgress(
                eq(fixture.workflow.id()), eq(2), anyMap());
        verify(fixture.repository).recordProgress(
                eq(fixture.workflow.id()), eq(3), anyMap());
        verify(fixture.repository).completeIfRunning(
                eq(fixture.workflow.id()), eq(4), anyMap());
    }

    @Test
    void shouldPersistErrorStateWhenAgentThrows() {
        Fixture fixture = fixture();
        when(fixture.agent.assessFacts(fixture.lawCase)).thenReturn("事实完整");
        when(fixture.agent.analyze(any(), any(), any()))
                .thenThrow(new IllegalStateException("model offline"));
        when(fixture.repository.findOwned(
                fixture.workflow.id(), fixture.caseId, fixture.principal.userId()))
                .thenReturn(Optional.of(fixture.workflow));

        assertThrows(IllegalStateException.class,
                () -> fixture.service.start(fixture.caseId, fixture.principal, "分析合同责任"));

        verify(fixture.repository).update(eq(fixture.workflow.id()),
                eq(LegalAgentState.ERROR), eq(0), anyMap(),
                eq("model offline"), any(Instant.class));
    }

    @Test
    void shouldRejectConfigurationBelowMinimumSteps() {
        Fixture fixture = fixture(3);

        ApiException exception = assertThrows(ApiException.class,
                () -> fixture.service.start(fixture.caseId, fixture.principal, "分析"));

        assertEquals("WORKFLOW_CONFIG_INVALID", exception.code());
        verifyNoInteractions(fixture.repository);
    }

    @Test
    void shouldResumeAfterRetrieveStepWithoutCallingModelAgain() {
        Fixture fixture = fixture();
        ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();
        Map<String, Object> persisted = mapper.convertValue(
                Map.of("factCheck", "事实完整", "chatResult", fixture.chatResult),
                new TypeReference<Map<String, Object>>() {
                });
        LegalWorkflow paused = new LegalWorkflow(fixture.workflow.id(), fixture.caseId,
                fixture.principal.userId(), fixture.workflow.goal(), LegalAgentState.PAUSED,
                2, 8, persisted, null, Instant.now(), Instant.now(), null);
        LegalWorkflow running = new LegalWorkflow(fixture.workflow.id(), fixture.caseId,
                fixture.principal.userId(), fixture.workflow.goal(), LegalAgentState.RUNNING,
                2, 8, persisted, null, Instant.now(), Instant.now(), null);
        when(fixture.repository.findOwned(
                fixture.workflow.id(), fixture.caseId, fixture.principal.userId()))
                .thenReturn(Optional.of(paused), Optional.of(running));
        when(fixture.repository.resumeIfPaused(fixture.workflow.id())).thenReturn(true);
        when(fixture.repository.completeIfRunning(
                eq(fixture.workflow.id()), eq(4), anyMap())).thenReturn(true);
        when(fixture.agent.buildEvidenceChecklist(fixture.lawCase)).thenReturn("补充证据清单");

        LegalWorkflowResult result = fixture.service.resume(
                fixture.caseId, fixture.workflow.id(), fixture.principal);

        assertEquals(fixture.workflow.id(), result.workflowId());
        verify(fixture.agent, never()).analyze(any(), any(), any());
        verify(fixture.agent).buildEvidenceChecklist(fixture.lawCase);
    }

    @Test
    void shouldRejectWorkflowForUnownedCaseBeforeCreatingState() {
        Fixture fixture = fixture();
        when(fixture.caseService.getOwned(fixture.caseId, fixture.principal))
                .thenThrow(new ApiException(org.springframework.http.HttpStatus.NOT_FOUND,
                        "CASE_NOT_FOUND", "案件不存在"));

        ApiException exception = assertThrows(ApiException.class,
                () -> fixture.service.start(fixture.caseId, fixture.principal, "分析"));

        assertEquals("CASE_NOT_FOUND", exception.code());
        verify(fixture.repository, never()).create(any(), any(), any(), anyInt());
    }

    private Fixture fixture() {
        return fixture(8);
    }

    private Fixture fixture(int maxSteps) {
        UUID caseId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        LawPrincipal principal = new LawPrincipal(userId, "user", "encoded",
                "用户", UserAccount.Role.USER, true);
        LawCase lawCase = new LawCase(caseId, userId, "合同争议",
                DisputeType.CONTRACT, CaseStatus.IN_PROGRESS,
                new CaseFacts("原告", "被告", "合同时间线", "请求退款", "1000",
                        null, "未收到起诉材料", "合同和转账记录"),
                Instant.now(), Instant.now());
        LegalWorkflow workflow = new LegalWorkflow(UUID.randomUUID(), caseId, userId,
                "分析合同责任", LegalAgentState.RUNNING, 0, maxSteps, Map.of(),
                null, Instant.now(), Instant.now(), null);
        CaseService caseService = mock(CaseService.class);
        LegalWorkflowAgent agent = mock(LegalWorkflowAgent.class);
        LegalWorkflowRepository repository = mock(LegalWorkflowRepository.class);
        AuditService auditService = mock(AuditService.class);
        when(caseService.getOwned(caseId, principal)).thenReturn(lawCase);
        when(repository.create(caseId, userId, "分析合同责任", maxSteps)).thenReturn(workflow);
        LegalFeatureProperties properties = new LegalFeatureProperties(
                new LegalFeatureProperties.Agent(true, maxSteps),
                new LegalFeatureProperties.Rag(true, true, 3, "local",
                        new LegalFeatureProperties.Cloud(false, ""), 4000),
                new LegalFeatureProperties.Mcp(false, List.of(), List.of()),
                new LegalFeatureProperties.OfficialSources(List.of("www.gov.cn"), 1024, 1000));
        LegalWorkflowService service = new LegalWorkflowService(properties, caseService,
                agent, repository, auditService, new ObjectMapper().findAndRegisterModules());
        LegalAnalysis analysis = new LegalAnalysis("应承担违约责任 [S1]",
                List.of(), List.of(), List.of("保存证据"));
        LegalCitation citation = new LegalCitation("civil-577", "民法典", "主席令",
                "第五百七十七条", "承担违约责任。", "https://www.gov.cn/test",
                "2021-01-01", "LAW", null, "REVIEWED");
        LegalChatResult chatResult = new LegalChatResult(analysis, List.of(citation),
                "应承担违约责任 [S1]", "免责声明", Instant.now());
        return new Fixture(caseId, principal, lawCase, workflow, agent,
                repository, service, chatResult, caseService);
    }

    private record Fixture(
            UUID caseId,
            LawPrincipal principal,
            LawCase lawCase,
            LegalWorkflow workflow,
            LegalWorkflowAgent agent,
            LegalWorkflowRepository repository,
            LegalWorkflowService service,
            LegalChatResult chatResult,
            CaseService caseService
    ) {
    }
}
