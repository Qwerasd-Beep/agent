package com.lawagent.agent;

import com.lawagent.auth.LawPrincipal;
import com.lawagent.casefile.LawCase;
import com.lawagent.chat.LegalChatResult;
import com.lawagent.chat.LegalChatService;
import com.lawagent.tools.CaseFactCompletenessTool;
import com.lawagent.tools.EvidenceChecklistTool;
import org.springframework.stereotype.Service;

@Service
public class LegalWorkflowAgent {

    private final LegalChatService chatService;

    public LegalWorkflowAgent(LegalChatService chatService) {
        this.chatService = chatService;
    }

    public String assessFacts(LawCase lawCase) {
        return new CaseFactCompletenessTool(lawCase).checkCaseFacts();
    }

    public LegalChatResult analyze(UUIDHolder holder, LawPrincipal principal, String goal) {
        return chatService.answer(holder.caseId(), principal, goal);
    }

    public String buildEvidenceChecklist(LawCase lawCase) {
        return new EvidenceChecklistTool(lawCase).buildEvidenceChecklist();
    }

    public record UUIDHolder(java.util.UUID caseId) {
    }
}
