package com.lawagent.tools;

import com.lawagent.casefile.CaseFacts;
import com.lawagent.casefile.LawCase;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

public class LawyerHandoffTool {

    private final LawCase lawCase;

    public LawyerHandoffTool(LawCase lawCase) {
        this.lawCase = lawCase;
    }

    @Tool(description = "生成供执业律师复核的案件交接摘要，不包含身份证明等敏感号码")
    public String createHandoffSummary(
            @ToolParam(description = "希望律师重点审核的问题") String focus,
            @ToolParam(description = "当前分析结论摘要") String analysisSummary) {
        CaseFacts facts = lawCase.facts();
        return """
                案件交接摘要
                案件：%s
                类型：%s
                诉求：%s
                对方：%s
                时间线：%s
                金额：%s
                已知期限：%s
                现有证据：%s
                重点复核：%s
                当前结论：%s
                说明：本摘要供律师接手复核，不构成正式法律意见。
                """.formatted(lawCase.title(), lawCase.disputeType(), value(facts.objective()),
                value(facts.counterparty()), value(facts.timeline()), value(facts.amount()),
                value(facts.knownDeadline()), value(facts.existingEvidence()),
                value(focus), value(analysisSummary));
    }

    private String value(String value) {
        return value == null || value.isBlank() ? "未提供" : value;
    }
}
