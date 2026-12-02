package com.lawagent.tools;

import com.lawagent.knowledge.LegalSourceRecord;
import com.lawagent.knowledge.OfficialLegalDocumentImportService;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

public class OfficialLegalDocumentImportTool {

    private final OfficialLegalDocumentImportService importService;

    public OfficialLegalDocumentImportTool(OfficialLegalDocumentImportService importService) {
        this.importService = importService;
    }

    @Tool(description = "管理员专用：从白名单官方页面导入待审核法规，审核前不会进入 RAG 引用")
    public LegalSourceRecord importOfficialLegalDocument(
            @ToolParam(description = "官方 HTTPS 页面地址") String url,
            @ToolParam(description = "法规名称，留空时使用页面标题", required = false) String title,
            @ToolParam(description = "文号，可为空", required = false) String documentNumber,
            @ToolParam(description = "条文编号") String article,
            @ToolParam(description = "生效日期 yyyy-MM-dd，可为空", required = false) String effectiveAt) {
        return importService.importPending(url, title, documentNumber, article, effectiveAt);
    }
}
