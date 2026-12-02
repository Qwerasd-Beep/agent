package com.lawagent.tools;

import com.lawagent.casefile.CaseFacts;
import com.lawagent.casefile.LawCase;
import org.springframework.ai.tool.annotation.Tool;

public class CaseSummaryTool {

    private final LawCase lawCase;

    public CaseSummaryTool(LawCase lawCase) {
        this.lawCase = lawCase;
    }

    @Tool(description = "整理当前案件事实，供律师交接或用户复核")
    public String summarizeCase() {
        CaseFacts facts = lawCase.facts();
        return """
                案件：%s
                类型：%s
                用户身份：%s
                对方：%s
                时间线：%s
                诉求：%s
                金额：%s
                已知期限：%s
                证据：%s
                """.formatted(lawCase.title(), lawCase.disputeType(), value(facts.userRole()),
                value(facts.counterparty()), value(facts.timeline()), value(facts.objective()),
                value(facts.amount()), value(facts.knownDeadline()), value(facts.existingEvidence()));
    }

    private String value(String value) {
        return value == null || value.isBlank() ? "未填写" : value;
    }
}
