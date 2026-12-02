package com.lawagent.chat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lawagent.advisor.LegalCallLoggingAdvisor;
import com.lawagent.auth.LawPrincipal;
import com.lawagent.auth.UserAccount;
import com.lawagent.casefile.CaseFacts;
import com.lawagent.casefile.CaseService;
import com.lawagent.casefile.CaseStatus;
import com.lawagent.casefile.DisputeType;
import com.lawagent.casefile.LawCase;
import com.lawagent.knowledge.LegalCitation;
import com.lawagent.material.MaterialService;
import com.lawagent.rag.LegalRagService;
import com.lawagent.tools.LegalToolCatalog;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.tool.ToolCallback;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class LegalChatServiceTest {

    @Test
    void shouldRefuseWhenKnowledgeBaseHasNoSupportingSource() {
        UUID caseId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        LawPrincipal principal = new LawPrincipal(userId, "user", "encoded", "用户",
                UserAccount.Role.USER, true);
        LawCase lawCase = new LawCase(caseId, userId, "合同退款", DisputeType.CONTRACT,
                CaseStatus.IN_PROGRESS, new CaseFacts(null, null, null, null, null, null, null, null),
                Instant.now(), Instant.now());

        CaseService caseService = mock(CaseService.class);
        ChatRepository chatRepository = mock(ChatRepository.class);
        LegalRagService ragService = mock(LegalRagService.class);
        MaterialService materialService = mock(MaterialService.class);
        LegalToolCatalog toolCatalog = mock(LegalToolCatalog.class);
        ChatModel chatModel = mock(ChatModel.class);

        when(caseService.getOwned(caseId, principal)).thenReturn(lawCase);
        when(chatRepository.recent(caseId, 20)).thenReturn(List.of());
        when(ragService.retrieve(anyString())).thenReturn(List.of());
        when(toolCatalog.caseAgentTools(any(), any())).thenReturn(new ToolCallback[0]);

        LegalChatService service = new LegalChatService(chatModel, caseService, chatRepository,
                ragService, materialService, new ObjectMapper(),
                new LegalCallLoggingAdvisor(false), toolCatalog);

        List<LegalChatService.ChatEvent> events = service
                .stream(caseId, principal, "我是否可以要求退款？")
                .collectList()
                .block();

        assertNotNull(events);
        assertEquals(2, events.size());
        assertTrue(events.get(0).data().contains("权威资料"));
        assertEquals("done", events.get(1).type());
        verify(chatRepository).add(eq(caseId), eq("USER"), anyString(), eq(List.of()));
        verify(chatRepository).add(eq(caseId), eq("ASSISTANT"), anyString(), eq(List.of()));
        verify(chatModel, never()).call(any(Prompt.class));
    }

    @Test
    void shouldRejectModelAnswerWithoutCitationMarker() {
        UUID caseId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        LawPrincipal principal = new LawPrincipal(userId, "user", "encoded", "用户",
                UserAccount.Role.USER, true);
        LawCase lawCase = new LawCase(caseId, userId, "劳动咨询", DisputeType.LABOR,
                CaseStatus.IN_PROGRESS, new CaseFacts(null, null, null, null, null, null, null, null),
                Instant.now(), Instant.now());
        LegalCitation citation = new LegalCitation("labor-10", "劳动合同法", "第六十五号",
                "第十条", "应当订立书面劳动合同。", "https://example.test", "2008-01-01");

        CaseService caseService = mock(CaseService.class);
        ChatRepository chatRepository = mock(ChatRepository.class);
        LegalRagService ragService = mock(LegalRagService.class);
        MaterialService materialService = mock(MaterialService.class);
        LegalToolCatalog toolCatalog = mock(LegalToolCatalog.class);
        ChatModel chatModel = mock(ChatModel.class);

        when(caseService.getOwned(caseId, principal)).thenReturn(lawCase);
        when(chatRepository.recent(caseId, 20)).thenReturn(List.of());
        when(ragService.retrieve(anyString())).thenReturn(List.of(citation));
        when(toolCatalog.caseAgentTools(any(), any())).thenReturn(new ToolCallback[0]);
        when(chatModel.call(any(Prompt.class))).thenReturn(new ChatResponse(
                List.of(new Generation(new AssistantMessage(
                        "{\"answer\":\"直接结论，没有引用\",\"missingFacts\":[],"
                                + "\"riskWarnings\":[],\"nextActions\":[]}")))));

        LegalChatService service = new LegalChatService(chatModel, caseService, chatRepository,
                ragService, materialService, new ObjectMapper(),
                new LegalCallLoggingAdvisor(false), toolCatalog);

        List<LegalChatService.ChatEvent> events = service
                .stream(caseId, principal, "劳动合同需要书面签订吗？")
                .collectList()
                .block();

        assertNotNull(events);
        String combined = events.stream().map(LegalChatService.ChatEvent::data)
                .reduce("", String::concat);
        assertTrue(combined.contains("未返回可核验的法规引用"));
        verify(chatRepository).add(eq(caseId), eq("ASSISTANT"),
                contains("未返回可核验的法规引用"), eq(List.of(citation)));
    }

    @Test
    void shouldParseStructuredAnswerAndPersistAssistantMessage() {
        UUID caseId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        LawPrincipal principal = new LawPrincipal(userId, "user", "encoded", "用户",
                UserAccount.Role.USER, true);
        LawCase lawCase = new LawCase(caseId, userId, "合同咨询", DisputeType.CONTRACT,
                CaseStatus.IN_PROGRESS, new CaseFacts(null, null, null, null, null, null, null, null),
                Instant.now(), Instant.now());
        LegalCitation citation = new LegalCitation("civil-577", "民法典", "主席令",
                "第五百七十七条", "违约责任示例。", "https://example.test", "2021-01-01");

        CaseService caseService = mock(CaseService.class);
        ChatRepository chatRepository = mock(ChatRepository.class);
        LegalRagService ragService = mock(LegalRagService.class);
        MaterialService materialService = mock(MaterialService.class);
        LegalToolCatalog toolCatalog = mock(LegalToolCatalog.class);
        ChatModel chatModel = mock(ChatModel.class);

        when(caseService.getOwned(caseId, principal)).thenReturn(lawCase);
        when(chatRepository.recent(caseId, 20)).thenReturn(List.of());
        when(ragService.retrieve(anyString())).thenReturn(List.of(citation));
        when(toolCatalog.caseAgentTools(any(), any())).thenReturn(new ToolCallback[0]);
        when(chatModel.call(any(Prompt.class))).thenReturn(new ChatResponse(
                List.of(new Generation(new AssistantMessage(
                        "{\"answer\":\"对方违约，应承担违约责任 [S1]。\","
                                + "\"missingFacts\":[\"合同履行期限\"],"
                                + "\"riskWarnings\":[\"注意诉讼时效\"],"
                                + "\"nextActions\":[\"收集付款凭证\"]}")))));

        LegalChatService service = new LegalChatService(chatModel, caseService, chatRepository,
                ragService, materialService, new ObjectMapper(),
                new LegalCallLoggingAdvisor(false), toolCatalog);

        List<LegalChatService.ChatEvent> events = service
                .stream(caseId, principal, "对方不履行合同怎么办？")
                .collectList()
                .block();

        String combined = events.stream().map(LegalChatService.ChatEvent::data)
                .reduce("", String::concat);
        assertTrue(combined.contains("对方违约"));
        assertTrue(combined.contains("缺失事实"));
        assertTrue(combined.contains("风险提示"));
        assertTrue(combined.contains("下一步行动"));
        verify(chatRepository).add(eq(caseId), eq("ASSISTANT"),
                contains("对方违约"), eq(List.of(citation)));
    }

    @Test
    void streamAndSynchronousAnswerShouldUseSameContentPath() {
        UUID caseId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        LawPrincipal principal = new LawPrincipal(userId, "user", "encoded", "用户",
                UserAccount.Role.USER, true);
        LawCase lawCase = new LawCase(caseId, userId, "劳动咨询", DisputeType.LABOR,
                CaseStatus.IN_PROGRESS, new CaseFacts(null, null, null, null, null, null, null, null),
                Instant.now(), Instant.now());
        LegalCitation citation = new LegalCitation("labor-10", "劳动合同法", "文号",
                "第十条", "建立劳动关系应订立书面合同。", "https://www.gov.cn/test",
                "2008-01-01", "LAW", null, "REVIEWED");
        CaseService caseService = mock(CaseService.class);
        ChatRepository chatRepository = mock(ChatRepository.class);
        LegalRagService ragService = mock(LegalRagService.class);
        MaterialService materialService = mock(MaterialService.class);
        LegalToolCatalog toolCatalog = mock(LegalToolCatalog.class);
        ChatModel chatModel = mock(ChatModel.class);
        ChatResponse response = new ChatResponse(List.of(new Generation(new AssistantMessage(
                "{\"answer\":\"应订立书面劳动合同 [S1]。\",\"missingFacts\":[],"
                        + "\"riskWarnings\":[],\"nextActions\":[\"保存合同\"]}"))));

        when(caseService.getOwned(caseId, principal)).thenReturn(lawCase);
        when(chatRepository.recent(caseId, 20)).thenReturn(List.of());
        when(ragService.retrieve(anyString())).thenReturn(List.of(citation));
        when(toolCatalog.caseAgentTools(any(), any())).thenReturn(new ToolCallback[0]);
        when(chatModel.call(any(Prompt.class))).thenReturn(response);
        LegalChatService service = new LegalChatService(chatModel, caseService, chatRepository,
                ragService, materialService, new ObjectMapper(),
                new LegalCallLoggingAdvisor(false), toolCatalog);

        LegalChatResult synchronous = service.answer(caseId, principal, "需要书面合同吗？");
        String streamed = service.stream(caseId, principal, "需要书面合同吗？")
                .filter(event -> "token".equals(event.type()))
                .map(LegalChatService.ChatEvent::data)
                .collectList()
                .block()
                .stream()
                .reduce("", String::concat);

        assertEquals(synchronous.content(), streamed);
        assertEquals(synchronous.citations(), List.of(citation));
    }

    @Test
    void shouldRejectAnswerThatMixValidAndFabricatedCitationMarkers() {
        UUID caseId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        LawPrincipal principal = new LawPrincipal(userId, "user", "encoded", "用户",
                UserAccount.Role.USER, true);
        LawCase lawCase = new LawCase(caseId, userId, "合同咨询", DisputeType.CONTRACT,
                CaseStatus.IN_PROGRESS, new CaseFacts(null, null, null, null, null, null, null, null),
                Instant.now(), Instant.now());
        LegalCitation citation = new LegalCitation("civil-577", "民法典", "主席令",
                "第五百七十七条", "承担违约责任。", "https://www.gov.cn/test",
                "2021-01-01", "LAW", null, "REVIEWED");
        CaseService caseService = mock(CaseService.class);
        ChatRepository chatRepository = mock(ChatRepository.class);
        LegalRagService ragService = mock(LegalRagService.class);
        MaterialService materialService = mock(MaterialService.class);
        LegalToolCatalog toolCatalog = mock(LegalToolCatalog.class);
        ChatModel chatModel = mock(ChatModel.class);
        when(caseService.getOwned(caseId, principal)).thenReturn(lawCase);
        when(chatRepository.recent(caseId, 20)).thenReturn(List.of());
        when(ragService.retrieve(anyString())).thenReturn(List.of(citation));
        when(toolCatalog.caseAgentTools(any(), any())).thenReturn(new ToolCallback[0]);
        when(chatModel.call(any(Prompt.class))).thenReturn(new ChatResponse(
                List.of(new Generation(new AssistantMessage(
                        "{\"answer\":\"真实依据 [S1]，伪造依据 [S9]。\",\"missingFacts\":[],"
                                + "\"riskWarnings\":[],\"nextActions\":[]}")))));
        LegalChatService service = new LegalChatService(chatModel, caseService, chatRepository,
                ragService, materialService, new ObjectMapper(),
                new LegalCallLoggingAdvisor(false), toolCatalog);

        LegalChatResult result = service.answer(caseId, principal, "如何主张违约责任？");

        assertTrue(result.content().contains("未返回可核验的法规引用"));
        assertFalse(result.content().contains("伪造依据"));
    }
}
