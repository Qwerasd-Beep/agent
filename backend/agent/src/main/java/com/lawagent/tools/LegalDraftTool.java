package com.lawagent.tools;

import com.lawagent.auth.LawPrincipal;
import com.lawagent.document.LegalDocument;
import com.lawagent.document.LegalDocumentService;
import com.lawagent.document.LegalTemplateType;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

import java.util.UUID;

public class LegalDraftTool {

    private final LegalDocumentService documentService;
    private final UUID caseId;
    private final LawPrincipal principal;

    public LegalDraftTool(LegalDocumentService documentService, UUID caseId, LawPrincipal principal) {
        this.documentService = documentService;
        this.caseId = caseId;
        this.principal = principal;
    }

    @Tool(description = "仅当用户明确要求生成文书草稿时调用；不会自动发送文书")
    public LegalDocument generateDraft(
            @ToolParam(description = "模板类型：CIVIL_COMPLAINT,CIVIL_DEFENSE,EVIDENCE_INDEX,LEGAL_OPINION,NOTICE_LETTER")
            String templateType,
            @ToolParam(description = "文书标题，可为空") String title,
            @ToolParam(description = "用户补充要求，可为空") String notes) {
        return documentService.generate(caseId, principal,
                new LegalDocumentService.GenerateRequest(
                        LegalTemplateType.valueOf(templateType), title, notes));
    }
}
