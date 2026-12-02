package com.lawagent.tools;

import com.lawagent.auth.LawPrincipal;
import com.lawagent.auth.UserAccount;
import com.lawagent.casefile.CaseFacts;
import com.lawagent.casefile.CaseStatus;
import com.lawagent.casefile.DisputeType;
import com.lawagent.casefile.LawCase;
import com.lawagent.document.LegalDocumentService;
import com.lawagent.knowledge.LegalKnowledgeRepository;
import com.lawagent.knowledge.LegalSourceReviewService;
import com.lawagent.knowledge.OfficialLegalDocumentImportService;
import com.lawagent.knowledge.OfficialLegalPageService;
import com.lawagent.material.MaterialService;
import org.junit.jupiter.api.Test;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.ObjectProvider;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class LegalToolCatalogTest {

    @Test
    void shouldNotExposeAdminToolsToNormalUser() {
        Set<String> names = toolNames(UserAccount.Role.USER);

        assertTrue(names.contains("checkCaseFacts"));
        assertTrue(names.contains("saveCaseNote"));
        assertFalse(names.contains("importOfficialLegalDocument"));
        assertFalse(names.contains("reviewLegalSource"));
        assertFalse(names.stream().anyMatch(name -> name.contains("Terminal")
                || name.contains("Download") || name.contains("Scrap")));
    }

    @Test
    void shouldExposeOfficialSourceToolsOnlyToAdmin() {
        Set<String> names = toolNames(UserAccount.Role.ADMIN);

        assertTrue(names.contains("readOfficialLegalPage"));
        assertTrue(names.contains("importOfficialLegalDocument"));
        assertTrue(names.contains("reviewLegalSource"));
    }

    private Set<String> toolNames(UserAccount.Role role) {
        LegalKnowledgeSearchTool knowledgeSearch = mock(LegalKnowledgeSearchTool.class);
        LegalDeadlineTool deadline = mock(LegalDeadlineTool.class);
        LegalDocumentService documents = mock(LegalDocumentService.class);
        MaterialService materials = mock(MaterialService.class);
        LegalKnowledgeRepository knowledgeRepository = mock(LegalKnowledgeRepository.class);
        OfficialLegalPageService pageService = mock(OfficialLegalPageService.class);
        OfficialLegalDocumentImportService importService =
                mock(OfficialLegalDocumentImportService.class);
        LegalSourceReviewService reviewService = mock(LegalSourceReviewService.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<com.lawagent.mcp.McpToolGateway> mcp = mock(ObjectProvider.class);
        when(mcp.getIfAvailable()).thenReturn(null);
        LegalToolCatalog catalog = new LegalToolCatalog(knowledgeSearch, deadline, documents,
                materials, knowledgeRepository, pageService, importService, reviewService, mcp);
        UUID caseId = UUID.randomUUID();
        LawPrincipal principal = new LawPrincipal(UUID.randomUUID(), "user", "encoded",
                "用户", role, true);
        LawCase lawCase = new LawCase(caseId, principal.userId(), "测试案件",
                DisputeType.CONTRACT, CaseStatus.IN_PROGRESS,
                new CaseFacts(null, null, null, null, null, null, null, null),
                Instant.now(), Instant.now());

        ToolCallback[] callbacks = catalog.caseAgentTools(lawCase, principal);
        return Arrays.stream(callbacks)
                .map(callback -> callback.getToolDefinition().name())
                .collect(Collectors.toSet());
    }
}
