package com.lawagent.tools;

import com.lawagent.casefile.CaseFacts;
import com.lawagent.casefile.LawCase;
import org.springframework.ai.tool.annotation.Tool;

import java.util.ArrayList;
import java.util.List;

public class CaseFactCompletenessTool {

    private final LawCase lawCase;

    public CaseFactCompletenessTool(LawCase lawCase) {
        this.lawCase = lawCase;
    }

    @Tool(description = "检查当前案件事实是否完整；任务结束或下一步行动前调用")
    public String checkCaseFacts() {
        CaseFacts facts = lawCase.facts();
        List<String> missing = new ArrayList<>();
        if (blank(facts.timeline())) missing.add("事实与时间线");
        if (blank(facts.objective())) missing.add("用户诉求");
        if (blank(facts.existingEvidence())) missing.add("现有证据");
        if (blank(facts.knownDeadline())) missing.add("已知期限");
        if (missing.isEmpty()) {
            return "案件基础事实已填写。仍需人工核对原始材料。";
        }
        return "仍需补充：" + String.join("、", missing);
    }

    private boolean blank(String value) {
        return value == null || value.isBlank();
    }
}
