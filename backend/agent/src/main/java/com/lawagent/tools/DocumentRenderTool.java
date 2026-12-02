package com.lawagent.tools;

import com.lawagent.auth.LawPrincipal;
import com.lawagent.document.LegalDocumentService;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

public class DocumentRenderTool {

    private final LegalDocumentService documentService;
    private final UUID caseId;
    private final LawPrincipal principal;

    public DocumentRenderTool(LegalDocumentService documentService, UUID caseId,
                              LawPrincipal principal) {
        this.documentService = documentService;
        this.caseId = caseId;
        this.principal = principal;
    }

    @Tool(description = "检查当前案件已生成文书的 DOCX/PDF 是否可下载；不会执行系统命令")
    public RenderResult renderExistingDocument(
            @ToolParam(description = "当前案件中的文书 UUID") String documentId,
            @ToolParam(description = "格式：docx 或 pdf") String format) {
        String safeFormat = "pdf".equalsIgnoreCase(format) ? "pdf" : "docx";
        UUID id;
        try {
            id = UUID.fromString(documentId);
        } catch (Exception exception) {
            return new RenderResult(false, "文书编号格式不正确", safeFormat, null, 0);
        }
        LegalDocumentService.Download download = documentService.download(
                caseId, id, safeFormat, principal);
        Path path = download.path();
        try {
            return new RenderResult(true, download.document().title(), safeFormat,
                    "/api/law/cases/" + caseId + "/drafts/" + id
                            + "/download?format=" + safeFormat,
                    Files.size(path));
        } catch (IOException exception) {
            return new RenderResult(false, "文书文件暂时不可用", safeFormat, null, 0);
        }
    }

    public record RenderResult(
            boolean available,
            String title,
            String format,
            String downloadUrl,
            long sizeBytes
    ) {
    }
}
