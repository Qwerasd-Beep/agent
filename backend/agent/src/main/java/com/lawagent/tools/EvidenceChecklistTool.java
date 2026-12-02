package com.lawagent.tools;

import com.lawagent.casefile.CaseFacts;
import com.lawagent.casefile.LawCase;
import org.springframework.ai.tool.annotation.Tool;

import java.util.LinkedHashSet;
import java.util.Set;

public class EvidenceChecklistTool {

    private final LawCase lawCase;

    public EvidenceChecklistTool(LawCase lawCase) {
        this.lawCase = lawCase;
    }

    @Tool(description = "根据当前案件事实生成证据清单和待补证据")
    public String buildEvidenceChecklist() {
        CaseFacts facts = lawCase.facts();
        Set<String> items = new LinkedHashSet<>();
        if (facts.timeline() != null) {
            items.add("能够证明事实经过的通知、聊天记录或邮件");
        }
        if (facts.amount() != null && !facts.amount().isBlank()) {
            items.add("付款凭证、转账记录、发票或对账记录");
        }
        if (lawCase.disputeType().name().equals("LABOR")) {
            items.add("劳动合同、工资记录、考勤记录和社保记录");
        }
        if (lawCase.disputeType().name().equals("CONSUMER")) {
            items.add("商品或服务页面、订单、支付记录和与经营者的沟通记录");
        }
        if (facts.existingEvidence() != null && !facts.existingEvidence().isBlank()) {
            items.add("已有证据原件：" + facts.existingEvidence());
        }
        items.add("所有电子证据保留原始载体和完整上下文");
        return "证据清单：\n- " + String.join("\n- ", items);
    }
}
