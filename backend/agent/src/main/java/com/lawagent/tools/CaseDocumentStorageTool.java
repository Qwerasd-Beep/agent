package com.lawagent.tools;

import com.lawagent.auth.LawPrincipal;
import com.lawagent.material.CaseMaterial;
import com.lawagent.material.MaterialService;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

import java.util.UUID;

public class CaseDocumentStorageTool {

    private final MaterialService materialService;
    private final UUID caseId;
    private final LawPrincipal principal;

    public CaseDocumentStorageTool(MaterialService materialService, UUID caseId,
                                   LawPrincipal principal) {
        this.materialService = materialService;
        this.caseId = caseId;
        this.principal = principal;
    }

    @Tool(description = "把用户确认保存的案件笔记写入当前案件受控存储，不会访问任意文件路径")
    public CaseMaterial saveCaseNote(
            @ToolParam(description = "用户明确要求保存的案件笔记正文") String content) {
        return materialService.saveTextNote(caseId, principal, content);
    }
}
