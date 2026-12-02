package com.lawagent.chat;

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
@RequestMapping("/law/cases/{caseId}/chat")
public class LegalChatController {

    private final LegalChatService chatService;

    public LegalChatController(LegalChatService chatService) {
        this.chatService = chatService;
    }

    @GetMapping
    public List<CaseMessage> history(@PathVariable UUID caseId,
                                     @AuthenticationPrincipal LawPrincipal principal) {
        return chatService.history(caseId, principal);
    }

    @PostMapping
    public LegalChatResult answer(@PathVariable UUID caseId,
                                  @Valid @RequestBody ChatRequest request,
                                  @AuthenticationPrincipal LawPrincipal principal) {
        return chatService.answer(caseId, principal, request.question());
    }

    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<Object>> stream(@PathVariable UUID caseId,
                                                @Valid @RequestBody ChatRequest request,
                                                @AuthenticationPrincipal LawPrincipal principal) {
        return chatService.stream(caseId, principal, request.question())
                .map(event -> ServerSentEvent.builder()
                        .event(event.type())
                        .data((Object) event)
                        .build());
    }

    public record ChatRequest(
            @NotBlank @Size(max = 4000) String question
    ) {
    }
}
