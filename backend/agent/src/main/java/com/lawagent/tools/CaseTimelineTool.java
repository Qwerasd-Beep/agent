package com.lawagent.tools;

import com.lawagent.casefile.CaseFacts;
import com.lawagent.casefile.LawCase;
import org.springframework.ai.tool.annotation.Tool;

public class CaseTimelineTool {

    private final LawCase lawCase;

    public CaseTimelineTool(LawCase lawCase) {
        this.lawCase = lawCase;
    }

    @Tool(description = "整理当前案件时间线、关键日期和已知期限；不会推测缺失日期")
    public String buildTimeline() {
        CaseFacts facts = lawCase.facts();
        return """
                关键日期：%s
                事实时间线：%s
                已知期限：%s
                提示：系统不会根据不完整材料推定起算日，请核对送达回证、合同约定和原始记录。
                """.formatted(value(facts.importantDate() == null ? null : facts.importantDate().toString()),
                value(facts.timeline()), value(facts.knownDeadline()));
    }

    private String value(String value) {
        return value == null || value.isBlank() ? "未填写" : value;
    }
}
