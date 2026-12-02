package com.lawagent.document;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lawagent.auth.LawPrincipal;
import com.lawagent.casefile.CaseService;
import com.lawagent.casefile.CaseFacts;
import com.lawagent.casefile.LawCase;
import com.lawagent.chat.ChatRepository;
import com.lawagent.common.ApiException;
import com.lawagent.material.FileStorageService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

@Service
public class LegalDocumentService {

    private final CaseService caseService;
    private final ChatRepository chatRepository;
    private final LegalDocumentRepository documentRepository;
    private final DocumentFileService fileService;
    private final FileStorageService storageService;
    private final ObjectMapper objectMapper;

    public LegalDocumentService(CaseService caseService,
                                ChatRepository chatRepository,
                                LegalDocumentRepository documentRepository,
                                DocumentFileService fileService,
                                FileStorageService storageService,
                                ObjectMapper objectMapper) {
        this.caseService = caseService;
        this.chatRepository = chatRepository;
        this.documentRepository = documentRepository;
        this.fileService = fileService;
        this.storageService = storageService;
        this.objectMapper = objectMapper;
    }

    public List<LegalDocument> list(UUID caseId, LawPrincipal principal) {
        caseService.getOwned(caseId, principal);
        return documentRepository.list(caseId);
    }

    @Transactional
    public LegalDocument generate(UUID caseId, LawPrincipal principal, GenerateRequest request) {
        LawCase lawCase = caseService.getOwned(caseId, principal);
        int version = documentRepository.nextVersion(caseId);
        String title = request.title() == null || request.title().isBlank()
                ? request.templateType().displayName()
                : request.title().trim();
        String content = composeDraft(lawCase, request.templateType(),
                chatRepository.latestAssistantContent(caseId), request.notes());
        UUID documentId = UUID.randomUUID();
        DocumentFileService.GeneratedPaths paths = fileService.generate(
                principal.userId(), caseId, documentId, title, content);
        return documentRepository.create(documentId, caseId, request.templateType(), title, content,
                paths.docxPath(), paths.pdfPath(), version);
    }

    public Download download(UUID caseId, UUID documentId, String format, LawPrincipal principal) {
        caseService.getOwned(caseId, principal);
        LegalDocumentRepository.StoredDocument stored = documentRepository.findStored(caseId, documentId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
                        "DOCUMENT_NOT_FOUND", "文书不存在"));
        String relative = "pdf".equalsIgnoreCase(format) ? stored.pdfPath() : stored.docxPath();
        Path path = storageService.safeResolve(relative);
        return new Download(stored.document(), path,
                "pdf".equalsIgnoreCase(format) ? "application/pdf" : "application/vnd.openxmlformats-officedocument.wordprocessingml.document");
    }

    private String composeDraft(LawCase lawCase, LegalTemplateType type,
                                String latestAnalysis, String notes) {
        CaseFacts facts = lawCase.facts();
        String analysis = latestAnalysis == null || latestAnalysis.isBlank()
                ? "请结合提交材料补充本部分的法律分析。"
                : latestAnalysis;
        String noteSection = notes == null || notes.isBlank() ? "" : "\n\n补充说明：\n" + notes.trim();
        return switch (type) {
            case CIVIL_COMPLAINT -> """
                    原告信息：【待补充】
                    被告信息：【待补充】

                    诉讼请求：
                    1. %s
                    2. 本案诉讼费用由被告承担。

                    事实与理由：
                    %s

                    法律分析草稿：
                    %s

                    证据目录：
                    %s%s
                    """.formatted(nullSafe(facts.objective(), "【待补充明确诉讼请求】"),
                    nullSafe(facts.timeline(), "【待补充争议事实和时间线】"),
                    analysis, nullSafe(facts.existingEvidence(), "【待补充证据】"), noteSection);
            case CIVIL_DEFENSE -> """
                    答辩人：【待补充】

                    答辩意见：
                    1. 对原告主张的事实和诉讼请求逐项回应。
                    2. 对证据的真实性、合法性、关联性发表意见。

                    事实与理由：
                    %s

                    法律分析草稿：
                    %s%s
                    """.formatted(nullSafe(facts.timeline(), "【待补充答辩事实】"), analysis, noteSection);
            case EVIDENCE_INDEX -> """
                    证据目录

                    争议概况：%s
                    证据说明：%s

                    分析辅助：
                    %s%s
                    """.formatted(nullSafe(facts.objective(), "【待补充】"),
                    nullSafe(facts.existingEvidence(), "【待补充现有证据】"), analysis, noteSection);
            case LEGAL_OPINION -> """
                    一、咨询事项
                    %s

                    二、已知事实
                    %s

                    三、法律分析
                    %s

                    四、风险与待核实事项
                    以上内容需结合原件、完整时间线和最新有效法规核实，不构成正式法律意见。%s
                    """.formatted(nullSafe(facts.objective(), "【待补充】"),
                    jsonFacts(facts), analysis, noteSection);
            case NOTICE_LETTER -> """
                    致：【待补充收件人】

                    事由：%s

                    基于现有事实：%s

                    现提出如下事项：
                    %s

                    法律分析供起草参考：
                    %s

                    本函为草稿，发送前应由专业人员审核。%s
                    """.formatted(lawCase.title(), nullSafe(facts.timeline(), "【待补充】"),
                    nullSafe(facts.objective(), "【待补充诉求】"), analysis, noteSection);
        };
    }

    private String jsonFacts(CaseFacts facts) {
        try {
            return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(facts);
        } catch (JsonProcessingException exception) {
            return String.valueOf(facts);
        }
    }

    private String nullSafe(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    public record GenerateRequest(
            @jakarta.validation.constraints.NotNull LegalTemplateType templateType,
            @jakarta.validation.constraints.Size(max = 180) String title,
            @jakarta.validation.constraints.Size(max = 2000) String notes
    ) {
    }

    public record Download(LegalDocument document, Path path, String contentType) {
    }
}
