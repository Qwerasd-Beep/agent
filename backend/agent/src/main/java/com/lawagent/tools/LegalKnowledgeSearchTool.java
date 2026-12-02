package com.lawagent.tools;

import com.lawagent.knowledge.LegalCitation;
import com.lawagent.rag.LegalRagService;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class LegalKnowledgeSearchTool {

    private final LegalRagService ragService;

    public LegalKnowledgeSearchTool(LegalRagService ragService) {
        this.ragService = ragService;
    }

    @Tool(description = "从已审核法律法规库检索权威依据")
    public List<LegalCitation> searchReviewedLaw(
            @ToolParam(description = "中国大陆法律检索问题") String query) {
        return ragService.retrieve(query);
    }
}
