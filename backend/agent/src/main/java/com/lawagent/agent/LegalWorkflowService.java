package com.lawagent.agent;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lawagent.agent.model.LegalAgentState;
import com.lawagent.agent.model.LegalWorkflow;
import com.lawagent.agent.model.LegalWorkflowAction;
import com.lawagent.agent.model.LegalWorkflowEvent;
import com.lawagent.agent.model.LegalWorkflowStep;
import com.lawagent.auth.LawPrincipal;
import com.lawagent.audit.AuditService;
import com.lawagent.casefile.CaseService;
import com.lawagent.casefile.LawCase;
import com.lawagent.chat.LegalChatResult;
import com.lawagent.common.ApiException;
import com.lawagent.config.LegalFeatureProperties;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;
import reactor.core.scheduler.Schedulers;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Service
public class LegalWorkflowService {

    private static final int FINISH_STEP = 4;

    private final LegalFeatureProperties properties;
    private final CaseService caseService;
    private final LegalWorkflowAgent agent;
    private final LegalWorkflowRepository workflowRepository;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;

    public LegalWorkflowService(
            LegalFeatureProperties properties,
            CaseService caseService,
            LegalWorkflowAgent agent,
            LegalWorkflowRepository workflowRepository,
            AuditService auditService,
            ObjectMapper objectMapper) {
        this.properties = properties;
        this.caseService = caseService;
        this.agent = agent;
        this.workflowRepository = workflowRepository;
        this.auditService = auditService;
        this.objectMapper = objectMapper;
    }

    public LegalWorkflowResult start(UUID caseId, LawPrincipal principal, String goal) {
        return start(caseId, principal, goal, event -> {
        });
    }

    private LegalWorkflowResult start(UUID caseId, LawPrincipal principal, String goal,
                                      Consumer<LegalWorkflowEvent> eventConsumer) {
        ensureEnabled();
        LawCase lawCase = caseService.getOwned(caseId, principal);
        int maxSteps = properties.agent().maxSteps();
        if (maxSteps < FINISH_STEP) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "WORKFLOW_CONFIG_INVALID",
                    "法律工作流至少需要 4 个步骤");
        }
        LegalWorkflow workflow = workflowRepository.create(
                caseId, principal.userId(), goal, maxSteps);
        try {
            return execute(workflow, lawCase, principal, goal, eventConsumer);
        } catch (WorkflowPausedException exception) {
            throw new ApiException(HttpStatus.CONFLICT, "WORKFLOW_PAUSED",
                    "工作流已暂停，可稍后恢复");
        } catch (Exception exception) {
            int currentStep = workflowRepository.findOwned(
                            workflow.id(), caseId, principal.userId())
                    .map(LegalWorkflow::currentStep)
                    .orElse(0);
            workflowRepository.update(workflow.id(), LegalAgentState.ERROR, currentStep,
                    Map.of(), exception.getMessage(), Instant.now());
            throw exception;
        }
    }

    public Flux<LegalWorkflowEvent> stream(UUID caseId, LawPrincipal principal, String goal) {
        return Flux.<LegalWorkflowEvent>create(sink -> {
                    try {
                        LegalWorkflowResult result = start(caseId, principal, goal, sink::next);
                        for (String chunk : chunk(result.answer())) {
                            sink.next(new LegalWorkflowEvent(
                                    "token", FINISH_STEP, "FINISH", Map.of("text", chunk)));
                        }
                        sink.next(new LegalWorkflowEvent("done", FINISH_STEP, "FINISH",
                                Map.of("workflowId", result.workflowId(),
                                        "citations", result.citations(),
                                        "analysis", result.analysis())));
                        sink.complete();
                    } catch (Exception exception) {
                        sink.next(new LegalWorkflowEvent("error", 0, "ERROR",
                                Map.of("message", safeMessage(exception))));
                        sink.complete();
                    }
                })
                .subscribeOn(Schedulers.boundedElastic());
    }

    private LegalWorkflowResult execute(LegalWorkflow workflow, LawCase lawCase,
                                        LawPrincipal principal, String goal,
                                        Consumer<LegalWorkflowEvent> eventConsumer) {
        Map<String, Object> state = new LinkedHashMap<>(workflow.result());
        int currentStep = workflow.currentStep();

        ensureRunnable(workflow, principal);
        if (currentStep < 1) {
            String factCheck = stepValue(workflow.id(), 1, LegalWorkflowAction.ASSESS_FACTS,
                    Map.of("goal", goal), () -> agent.assessFacts(lawCase),
                    eventConsumer);
            state.put("factCheck", factCheck);
            currentStep = 1;
            workflowRepository.recordProgress(workflow.id(), currentStep, state);
        }

        ensureRunnable(workflow, principal);
        if (currentStep < 2) {
            LegalChatResult analysis = stepValue(workflow.id(), 2,
                    LegalWorkflowAction.RETRIEVE_LAW_AND_ANALYZE, Map.of("goal", goal),
                    () -> agent.analyze(new LegalWorkflowAgent.UUIDHolder(lawCase.id()),
                            principal, goal),
                    eventConsumer);
            state.put("chatResult", analysis);
            currentStep = 2;
            workflowRepository.recordProgress(workflow.id(), currentStep, state);
        }

        ensureRunnable(workflow, principal);
        if (currentStep < 3) {
            String evidenceChecklist = stepValue(workflow.id(), 3,
                    LegalWorkflowAction.BUILD_EVIDENCE_CHECKLIST,
                    Map.of("disputeType", lawCase.disputeType().name()),
                    () -> agent.buildEvidenceChecklist(lawCase),
                    eventConsumer);
            state.put("evidenceChecklist", evidenceChecklist);
            currentStep = 3;
            workflowRepository.recordProgress(workflow.id(), currentStep, state);
        }

        LegalChatResult chatResult = objectMapper.convertValue(
                state.get("chatResult"), LegalChatResult.class);
        String factCheck = String.valueOf(state.getOrDefault("factCheck", ""));
        String evidenceChecklist = String.valueOf(state.getOrDefault("evidenceChecklist", ""));
        LegalWorkflowResult result = new LegalWorkflowResult(workflow.id(), factCheck,
                chatResult.analysis(), chatResult.citations(), evidenceChecklist,
                chatResult.content());

        ensureRunnable(workflow, principal);
        if (currentStep < FINISH_STEP) {
            workflowRepository.addStep(workflow.id(), FINISH_STEP, LegalWorkflowAction.FINISH,
                    "COMPLETED", Map.of(), Map.of("state", "COMPLETED"), null);
            eventConsumer.accept(new LegalWorkflowEvent("step_result", FINISH_STEP,
                    LegalWorkflowAction.FINISH.name(), Map.of("state", "COMPLETED")));
        }
        Map<String, Object> resultMap = objectMapper.convertValue(result,
                new TypeReference<Map<String, Object>>() {
                });
        if (!workflowRepository.completeIfRunning(workflow.id(), FINISH_STEP, resultMap)) {
            throw new WorkflowPausedException();
        }
        auditService.record(principal, lawCase.id(), "LEGAL_WORKFLOW_COMPLETED",
                Map.of("workflowId", workflow.id(), "steps", FINISH_STEP));
        return result;
    }

    private <T> T stepValue(UUID workflowId, int number, LegalWorkflowAction action,
                            Map<String, Object> input, ValueSupplier<T> supplier,
                            Consumer<LegalWorkflowEvent> eventConsumer) {
        T value = supplier.get();
        Map<String, Object> output = value instanceof Map<?, ?> map
                ? objectMapper.convertValue(map, new TypeReference<Map<String, Object>>() {
                })
                : Map.of("value", value == null ? "" : value);
        workflowRepository.addStep(workflowId, number, action,
                "COMPLETED", input, output, null);
        eventConsumer.accept(new LegalWorkflowEvent(
                "step_result", number, action.name(), output));
        return value;
    }

    private void ensureRunnable(LegalWorkflow workflow, LawPrincipal principal) {
        LegalWorkflow current = workflowRepository.findOwned(
                        workflow.id(), workflow.caseId(), principal.userId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
                        "WORKFLOW_NOT_FOUND", "工作流不存在"));
        if (current.state() == LegalAgentState.PAUSED) {
            throw new WorkflowPausedException();
        }
        if (current.state() != LegalAgentState.RUNNING) {
            throw new ApiException(HttpStatus.CONFLICT, "WORKFLOW_NOT_RUNNING",
                    "工作流当前不可继续执行");
        }
    }

    public LegalWorkflow result(UUID caseId, UUID workflowId, LawPrincipal principal) {
        caseService.getOwned(caseId, principal);
        return workflowRepository.findOwned(workflowId, caseId, principal.userId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
                        "WORKFLOW_NOT_FOUND", "工作流不存在"));
    }

    public LegalWorkflow latest(UUID caseId, LawPrincipal principal) {
        caseService.getOwned(caseId, principal);
        return workflowRepository.findLatest(caseId, principal.userId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
                        "WORKFLOW_NOT_FOUND", "当前案件还没有工作流"));
    }

    public List<LegalWorkflowStep> steps(UUID caseId, UUID workflowId, LawPrincipal principal) {
        result(caseId, workflowId, principal);
        return workflowRepository.steps(workflowId);
    }

    @Transactional
    public LegalWorkflow pause(UUID caseId, UUID workflowId, LawPrincipal principal) {
        LegalWorkflow workflow = result(caseId, workflowId, principal);
        if (workflow.state() != LegalAgentState.RUNNING
                || !workflowRepository.pauseIfRunning(workflowId)) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "WORKFLOW_NOT_RUNNING", "工作流当前不可暂停");
        }
        return result(caseId, workflowId, principal);
    }

    public LegalWorkflowResult resume(UUID caseId, UUID workflowId, LawPrincipal principal) {
        LegalWorkflow workflow = result(caseId, workflowId, principal);
        if (workflow.state() != LegalAgentState.PAUSED
                || !workflowRepository.resumeIfPaused(workflowId)) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "WORKFLOW_NOT_PAUSED", "工作流当前不可恢复");
        }
        LawCase lawCase = caseService.getOwned(caseId, principal);
        LegalWorkflow resumed = result(caseId, workflowId, principal);
        try {
            return execute(resumed, lawCase, principal, resumed.goal(), event -> {
            });
        } catch (WorkflowPausedException exception) {
            throw new ApiException(HttpStatus.CONFLICT, "WORKFLOW_PAUSED",
                    "工作流已再次暂停");
        } catch (Exception exception) {
            int currentStep = workflowRepository.findOwned(
                            workflowId, caseId, principal.userId())
                    .map(LegalWorkflow::currentStep)
                    .orElse(workflow.currentStep());
            workflowRepository.update(workflowId, LegalAgentState.ERROR, currentStep,
                    Map.of(), exception.getMessage(), Instant.now());
            throw exception;
        }
    }

    private List<String> chunk(String answer) {
        String safeAnswer = answer == null ? "" : answer;
        return IntStream.iterate(0, start -> start < safeAnswer.length(), start -> start + 80)
                .mapToObj(start -> safeAnswer.substring(
                        start, Math.min(start + 80, safeAnswer.length())))
                .collect(Collectors.toList());
    }

    private String safeMessage(Exception exception) {
        return exception.getMessage() == null || exception.getMessage().isBlank()
                ? "工作流执行失败" : exception.getMessage();
    }

    private void ensureEnabled() {
        if (!properties.agent().workflowEnabled()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                    "WORKFLOW_DISABLED", "法律工作流未启用");
        }
    }

    @FunctionalInterface
    private interface ValueSupplier<T> {
        T get();
    }

    private static final class WorkflowPausedException extends RuntimeException {
    }
}
