package com.lawagent.advisor;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClientMessageAggregator;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisor;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisorChain;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.util.regex.Pattern;

@Component
@Slf4j
public class LegalCallLoggingAdvisor implements CallAdvisor, StreamAdvisor {

    private static final Pattern CITATION_MARKER = Pattern.compile("\\[S\\d+]");

    private final boolean enabled;

    public LegalCallLoggingAdvisor(@Value("${law-agent.monitoring.log-calls:false}") boolean enabled) {
        this.enabled = enabled;
    }

    @Override
    public String getName() {
        return this.getClass().getSimpleName();
    }

    @Override
    public int getOrder() {
        return 100;
    }

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
        long startedAt = System.nanoTime();
        logRequest(request);
        ChatClientResponse response = chain.nextCall(request);
        logResponse(response, System.nanoTime() - startedAt);
        return response;
    }

    @Override
    public Flux<ChatClientResponse> adviseStream(ChatClientRequest request, StreamAdvisorChain chain) {
        long startedAt = System.nanoTime();
        logRequest(request);
        Flux<ChatClientResponse> responses = chain.nextStream(request);
        return new ChatClientMessageAggregator()
                .aggregateChatClientResponse(responses, response -> logResponse(response,
                        System.nanoTime() - startedAt));
    }

    private void logRequest(ChatClientRequest request) {
        if (!enabled) {
            return;
        }
        int messages = request.prompt() == null ? 0 : request.prompt().getInstructions().size();
        long chars = request.prompt() == null ? 0 : request.prompt().getInstructions().stream()
                .mapToLong(message -> message.getText() == null ? 0 : message.getText().length())
                .sum();
        Object caseId = request.context() == null ? null : request.context().get("lawCaseId");
        log.info("law-ai-call start, caseId={}, messages={}, promptChars={}", caseId, messages, chars);
    }

    private void logResponse(ChatClientResponse response, long elapsedNanos) {
        if (!enabled) {
            return;
        }
        String text = response == null || response.chatResponse() == null
                || response.chatResponse().getResult() == null
                || response.chatResponse().getResult().getOutput() == null
                ? ""
                : response.chatResponse().getResult().getOutput().getText();
        log.info("law-ai-call finish, responseChars={}, hasCitation={}, elapsedMs={}",
                text == null ? 0 : text.length(),
                text != null && CITATION_MARKER.matcher(text).find(),
                elapsedNanos / 1_000_000.0);
    }
}
