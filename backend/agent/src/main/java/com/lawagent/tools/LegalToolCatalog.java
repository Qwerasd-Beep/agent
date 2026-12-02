package com.lawagent.tools;

import com.lawagent.auth.LawPrincipal;
import com.lawagent.auth.UserAccount;
import com.lawagent.casefile.LawCase;
import com.lawagent.document.LegalDocumentService;
import com.lawagent.knowledge.LegalKnowledgeRepository;
import com.lawagent.knowledge.LegalSourceReviewService;
import com.lawagent.knowledge.OfficialLegalDocumentImportService;
import com.lawagent.knowledge.OfficialLegalPageService;
import com.lawagent.mcp.McpToolGateway;
import com.lawagent.material.MaterialService;
import org.springframework.ai.support.ToolCallbacks;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class LegalToolCatalog {

    private final LegalKnowledgeSearchTool knowledgeSearchTool;
    private final LegalDeadlineTool deadlineTool;
    private final LegalDocumentService documentService;
    private final MaterialService materialService;
    private final LegalKnowledgeRepository knowledgeRepository;
    private final OfficialLegalPageService officialPageService;
    private final OfficialLegalDocumentImportService importService;
    private final LegalSourceReviewService sourceReviewService;
    private final ObjectProvider<McpToolGateway> mcpGateway;

    public LegalToolCatalog(LegalKnowledgeSearchTool knowledgeSearchTool,
                            LegalDeadlineTool deadlineTool,
                            LegalDocumentService documentService,
                            MaterialService materialService,
                            LegalKnowledgeRepository knowledgeRepository,
                            OfficialLegalPageService officialPageService,
                            OfficialLegalDocumentImportService importService,
                            LegalSourceReviewService sourceReviewService,
                            ObjectProvider<McpToolGateway> mcpGateway) {
        this.knowledgeSearchTool = knowledgeSearchTool;
        this.deadlineTool = deadlineTool;
        this.documentService = documentService;
        this.materialService = materialService;
        this.knowledgeRepository = knowledgeRepository;
        this.officialPageService = officialPageService;
        this.importService = importService;
        this.sourceReviewService = sourceReviewService;
        this.mcpGateway = mcpGateway;
    }

    public ToolCallback[] caseAgentTools(LawCase lawCase, LawPrincipal principal) {
        List<Object> tools = new ArrayList<>(List.of(
                new CaseFactCompletenessTool(lawCase),
                new CaseSummaryTool(lawCase),
                new EvidenceChecklistTool(lawCase),
                new LegalScopeGuardTool(lawCase),
                new CaseTimelineTool(lawCase),
                knowledgeSearchTool,
                new LegalCitationLookupTool(knowledgeRepository),
                deadlineTool,
                new LegalDraftTool(documentService, lawCase.id(), principal),
                new DocumentRenderTool(documentService, lawCase.id(), principal),
                new CaseDocumentStorageTool(materialService, lawCase.id(), principal),
                new DocumentRedactionTool(),
                new LawyerHandoffTool(lawCase),
                new TerminateLegalWorkflowTool()
        ));
        if (principal.role() == UserAccount.Role.ADMIN) {
            tools.add(new OfficialLegalPageReaderTool(officialPageService));
            tools.add(new OfficialLegalDocumentImportTool(importService));
            tools.add(new LegalSourceReviewTool(sourceReviewService));
        }
        List<ToolCallback> callbacks = new ArrayList<>(List.of(
                ToolCallbacks.from(tools.toArray())));
        McpToolGateway gateway = mcpGateway.getIfAvailable();
        if (gateway != null) {
            callbacks.addAll(gateway.reviewedToolCallbacks(principal, lawCase.id()));
        }
        return callbacks.toArray(ToolCallback[]::new);
    }
}
