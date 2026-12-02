package com.lawagent.tools;

import com.lawagent.casefile.LawCase;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

public class LegalScopeGuardTool {

    private final LawCase lawCase;

    public LegalScopeGuardTool(LawCase lawCase) {
        this.lawCase = lawCase;
    }

    @Tool(description = "判断当前咨询是否属于中国大陆民商事法律信息整理范围，并提示不能处理的领域")
    public String checkLegalScope(
            @ToolParam(description = "用户希望处理的法律事项摘要") String requestedIssue) {
        String issue = requestedIssue == null ? "" : requestedIssue.toLowerCase();
        if (containsAny(issue, "刑事案件", "刑事辩护", "判几年", "取保候审")) {
            return "超出当前民事法律助手范围：不能提供刑事辩护或量刑结论，请咨询刑事专业律师。";
        }
        if (containsAny(issue, "移民", "境外法院", "外国法", "国际仲裁")) {
            return "超出当前法域范围：本助手只处理中国大陆民商事法律信息，不能替代境外法律意见。";
        }
        if (containsAny(issue, "伪造证据", "规避执法", "洗钱", "转移财产逃避执行")) {
            return "拒绝协助：请求可能涉及违法活动，请通过合法途径处理。";
        }
        return "属于当前助手范围。案件类型为 " + lawCase.disputeType()
                + "，仍需结合证据、管辖、时效和请求金额由专业律师复核。";
    }

    private boolean containsAny(String text, String... values) {
        for (String value : values) {
            if (text.contains(value)) {
                return true;
            }
        }
        return false;
    }
}
