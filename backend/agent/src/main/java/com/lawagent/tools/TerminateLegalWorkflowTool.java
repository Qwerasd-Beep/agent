package com.lawagent.tools;

import org.springframework.ai.tool.annotation.Tool;

public class TerminateLegalWorkflowTool {

    @Tool(description = "当前法律任务已经完成或必须等待用户补充信息时结束工作流")
    public String terminateLegalWorkflow() {
        return "LEGAL_WORKFLOW_TERMINATE";
    }
}
