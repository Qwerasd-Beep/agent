package com.lawagent.agent;

import com.lawagent.agent.model.LegalWorkflow;
import com.lawagent.agent.model.LegalWorkflowEvent;
import com.lawagent.agent.model.LegalWorkflowStep;
import com.lawagent.auth.LawPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/law/cases/{caseId}/workflow")
public class LegalWorkflowController {

    private final LegalWorkflowService workflowService;

    public LegalWorkflowController(LegalWorkflowService workflowService) {
        this.workflowService = workflowService;
    }

    @PostMapping
    public LegalWorkflowResult start(@PathVariable UUID caseId,
                                     @Valid @RequestBody WorkflowRequest request,
                                     @AuthenticationPrincipal LawPrincipal principal) {
        return workflowService.start(caseId, principal, request.goal().trim());
    }

    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<Object>> stream(@PathVariable UUID caseId,
                                                @Valid @RequestBody WorkflowRequest request,
                                                @AuthenticationPrincipal LawPrincipal principal) {
        return workflowService.stream(caseId, principal, request.goal().trim())
                .map(event -> ServerSentEvent.builder()
                        .event(event.type())
                        .data((Object) event)
                        .build());
    }

    @GetMapping("/latest")
    public LegalWorkflow latest(@PathVariable UUID caseId,
                                @AuthenticationPrincipal LawPrincipal principal) {
        return workflowService.latest(caseId, principal);
    }

    @GetMapping("/{workflowId}")
    public LegalWorkflow result(@PathVariable UUID caseId,
                                @PathVariable UUID workflowId,
                                @AuthenticationPrincipal LawPrincipal principal) {
        return workflowService.result(caseId, workflowId, principal);
    }

    @GetMapping("/{workflowId}/steps")
    public List<LegalWorkflowStep> steps(@PathVariable UUID caseId,
                                         @PathVariable UUID workflowId,
                                         @AuthenticationPrincipal LawPrincipal principal) {
        return workflowService.steps(caseId, workflowId, principal);
    }

    @PostMapping("/{workflowId}/pause")
    public LegalWorkflow pause(@PathVariable UUID caseId,
                               @PathVariable UUID workflowId,
                               @AuthenticationPrincipal LawPrincipal principal) {
        return workflowService.pause(caseId, workflowId, principal);
    }

    @PostMapping("/{workflowId}/resume")
    public LegalWorkflowResult resume(@PathVariable UUID caseId,
                                      @PathVariable UUID workflowId,
                                      @AuthenticationPrincipal LawPrincipal principal) {
        return workflowService.resume(caseId, workflowId, principal);
    }

    public record WorkflowRequest(
            @NotBlank @Size(max = 4000) String goal
    ) {
    }
}
