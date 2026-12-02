package com.lawagent.tools;

import com.lawagent.knowledge.LegalSourceRecord;
import com.lawagent.knowledge.LegalSourceReviewService;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

public class LegalSourceReviewTool {

    private final LegalSourceReviewService reviewService;

    public LegalSourceReviewTool(LegalSourceReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @Tool(description = "管理员专用：审核法规来源；批准的来源会进入权威引用库，拒绝的来源不会用于回答")
    public LegalSourceRecord reviewLegalSource(
            @ToolParam(description = "待审核法规来源编号") String sourceId,
            @ToolParam(description = "是否批准") boolean approved,
            @ToolParam(description = "拒绝原因，批准时可为空", required = false) String reason) {
        return approved ? reviewService.approve(sourceId) : reviewService.reject(sourceId, reason);
    }
}
