package com.lawagent.chat;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lawagent.advisor.LegalCallLoggingAdvisor;
import com.lawagent.auth.LawPrincipal;
import com.lawagent.casefile.CaseService;
import com.lawagent.casefile.LawCase;
import com.lawagent.knowledge.LegalCitation;
import com.lawagent.material.CaseMaterial;
import com.lawagent.material.MaterialService;
import com.lawagent.rag.LegalRagService;
import com.lawagent.tools.LegalToolCatalog;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.scheduler.Schedulers;

import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class LegalChatService {

    private static final int CONTEXT_MESSAGE_LIMIT = 20;
    private static final String DISCLAIMER =
            "本回答用于一般法律信息整理和文书草稿，不构成正式法律意见，也不能替代执业律师。";
    private static final String REFUSAL_NO_CITATION =
            "模型未返回可核验的法规引用，系统无法确认该回答。请补充事实后重试，或咨询执业律师。";
    private static final String REFUSAL_INVALID_STRUCTURE =
            "模型返回格式不符合要求，系统无法确认该回答。请稍后重试或咨询执业律师。";
    private static final Pattern CITATION_MARKER = Pattern.compile("\\[S(\\d+)]");

    private final ChatClient chatClient;
    private final CaseService caseService;
    private final ChatRepository chatRepository;
    private final LegalRagService ragService;
    private final MaterialService materialService;
    private final ObjectMapper objectMapper;
    private final LegalToolCatalog toolCatalog;

    public LegalChatService(ChatModel chatModel,
                            CaseService caseService,
                            ChatRepository chatRepository,
                            LegalRagService ragService,
                            MaterialService materialService,
                            ObjectMapper objectMapper,
                            LegalCallLoggingAdvisor loggingAdvisor,
                            LegalToolCatalog toolCatalog) {
        this.chatClient = ChatClient.builder(chatModel)
                .defaultAdvisors(loggingAdvisor)
                .build();
        this.caseService = caseService;
        this.chatRepository = chatRepository;
        this.ragService = ragService;
        this.materialService = materialService;
        this.objectMapper = objectMapper;
        this.toolCatalog = toolCatalog;
    }

    public List<CaseMessage> history(UUID caseId, LawPrincipal principal) {
        caseService.getOwned(caseId, principal);
        return chatRepository.list(caseId);
    }

    public Flux<ChatEvent> stream(UUID caseId, LawPrincipal principal, String question) {
        return Flux.defer(() -> {
                    LegalChatResult result = answer(caseId, principal, question);
                    List<ChatEvent> events = java.util.stream.IntStream
                            .iterate(0, start -> start < result.content().length(), start -> start + 80)
                            .mapToObj(start -> new ChatEvent("token",
                                    result.content().substring(start,
                                            Math.min(start + 80, result.content().length())),
                                    List.of()))
                            .collect(Collectors.toCollection(java.util.ArrayList::new));
                    events.add(new ChatEvent("done", DISCLAIMER, result.citations()));
                    return Flux.fromIterable(events);
                })
                .subscribeOn(Schedulers.boundedElastic())
                .onErrorResume(exception -> Flux.just(
                        new ChatEvent("error", "回答生成失败，请稍后重试。", List.of())));
    }

    public LegalChatResult answer(UUID caseId, LawPrincipal principal, String question) {
        LawCase lawCase = caseService.getOwned(caseId, principal);
        List<CaseMessage> recentHistory = chatRepository.recent(caseId, CONTEXT_MESSAGE_LIMIT);
        chatRepository.add(caseId, "USER", question.trim(), List.of());
        List<LegalCitation> citations = ragService.retrieve(buildRetrievalQuery(lawCase, question));
        if (citations.isEmpty()) {
            String refusal = "现有法规库中没有找到足以支持该结论的权威资料。请补充争议类型、关键事实、"
                    + "时间节点和您的诉求，或咨询执业律师。";
            chatRepository.add(caseId, "ASSISTANT", refusal, List.of());
            return new LegalChatResult(
                    new LegalAnalysis(refusal, List.of(), List.of(), List.of()),
                    List.of(), refusal, DISCLAIMER, java.time.Instant.now());
        }

        String prompt = buildPrompt(lawCase, principal, question, citations, recentHistory);
        LegalAnalysis resultAnalysis;
        try {
            LegalAnalysis analysis = chatClient.prompt()
                    .system(systemPrompt())
                    .user(prompt)
                    .advisors(spec -> spec.param("lawCaseId", caseId))
                    .toolCallbacks(toolCatalog.caseAgentTools(lawCase, principal))
                    .call()
                    .entity(LegalAnalysis.class);
            String answer = analysis == null ? "" : analysis.answer();
            resultAnalysis = validateCitation(answer, citations)
                    ? analysis
                    : new LegalAnalysis(REFUSAL_NO_CITATION, List.of(), List.of(), List.of());
        } catch (Exception exception) {
            resultAnalysis = new LegalAnalysis(REFUSAL_INVALID_STRUCTURE, List.of(), List.of(), List.of());
        }
        String assistantAnswer = renderAnswer(resultAnalysis);
        chatRepository.add(caseId, "ASSISTANT", assistantAnswer, citations);
        return new LegalChatResult(resultAnalysis, citations, assistantAnswer,
                DISCLAIMER, java.time.Instant.now());
    }

    private String renderAnswer(LegalAnalysis analysis) {
        StringBuilder text = new StringBuilder();
        text.append(analysis.answer() == null ? "" : analysis.answer().trim());
        appendSection(text, "\n\n缺失事实", analysis.missingFacts());
        appendSection(text, "\n\n风险提示", analysis.riskWarnings());
        appendSection(text, "\n\n下一步行动", analysis.nextActions());
        return text.toString().trim();
    }

    private void appendSection(StringBuilder text, String title, List<String> items) {
        if (items == null || items.isEmpty()) {
            return;
        }
        text.append(title).append("：");
        for (String item : items) {
            if (item != null && !item.isBlank()) {
                text.append("\n- ").append(item.trim());
            }
        }
    }

    private boolean validateCitation(String answer, List<LegalCitation> citations) {
        if (answer == null || answer.isBlank()) {
            return false;
        }
        var matcher = CITATION_MARKER.matcher(answer);
        boolean found = false;
        while (matcher.find()) {
            int index = Integer.parseInt(matcher.group(1));
            if (index < 1 || index > citations.size()) {
                return false;
            }
            found = true;
        }
        return found;
    }

    private String systemPrompt() {
        return """
                你是中国大陆民商事法律信息助手，面向普通个人用户。
                必须遵守以下规则：
                1. 仅依据用户提供的事实和“法规资料”给出法律分析，不得使用未提供的外部知识补造法条、案例或结论。
                2. 必须只返回一个 JSON 对象。answer 字段中的每个实质性法律结论都必须紧跟 [S1]、[S2] 形式的来源编号，
                   且只能引用“法规资料”中存在的编号；没有来源时明确说明依据不足并追问。
                3. 不得预测胜诉率、承诺结果，不得冒充律师，不得指导伪造证据、规避执法或实施违法行为。
                4. 输出使用简体中文，先总结问题，再给出法律依据、风险、证据清单和下一步行动。
                5. 涉及诉讼时效、开庭、上诉、劳动仲裁等期限时，提醒用户核对原始材料并及时咨询专业人士。
                6. 结尾必须包含：“%s”
                """.formatted(DISCLAIMER);
    }

    private String buildPrompt(LawCase lawCase, LawPrincipal principal, String question,
                               List<LegalCitation> citations, List<CaseMessage> recentHistory) {
        String history = recentHistory.stream()
                .map(message -> message.role() + ": " + message.content())
                .collect(Collectors.joining("\n"));
        String materials = materialService.list(lawCase.id(), principal).stream()
                .map(CaseMaterial::extractedText)
                .filter(text -> text != null && !text.isBlank())
                .map(text -> text.length() > 12_000 ? text.substring(0, 12_000) : text)
                .collect(Collectors.joining("\n---\n"));
        String sources = java.util.stream.IntStream.range(0, citations.size())
                .mapToObj(index -> {
                    LegalCitation citation = citations.get(index);
                    return "[S" + (index + 1) + "] " + citation.title() + " " + citation.article()
                            + "\n" + citation.excerpt();
                })
                .collect(Collectors.joining("\n\n"));
        return """
                案件标题：%s
                争议类型：%s
                案件事实：
                %s

                用户材料摘录：
                %s

                最近对话：
                %s

                本次问题：
                %s

                法规资料：
                %s
                """.formatted(lawCase.title(), lawCase.disputeType(), factsJson(lawCase.facts()),
                materials.isBlank() ? "暂无可用材料文本" : materials,
                history.isBlank() ? "这是首次咨询" : history,
                question, sources);
    }

    private String buildRetrievalQuery(LawCase lawCase, String question) {
        return lawCase.disputeType() + " " + lawCase.title() + " " + question + " "
                + factsJson(lawCase.facts());
    }

    private String factsJson(Object facts) {
        try {
            return objectMapper.writeValueAsString(facts);
        } catch (JsonProcessingException exception) {
            return String.valueOf(facts);
        }
    }

    public record ChatEvent(String type, String data, List<LegalCitation> citations) {
    }
}
