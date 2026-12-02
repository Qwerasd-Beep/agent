package com.lawagent.mcp;

import com.lawagent.knowledge.LegalCitation;
import com.lawagent.knowledge.LegalKnowledgeRepository;
import com.lawagent.knowledge.LegalSourceRecord;
import com.lawagent.rag.LegalRagService;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class LegalMcpReadTools {

    private final ObjectProvider<LegalRagService> ragService;
    private final LegalKnowledgeRepository knowledgeRepository;

    public LegalMcpReadTools(ObjectProvider<LegalRagService> ragService,
                             LegalKnowledgeRepository knowledgeRepository) {
        this.ragService = ragService;
        this.knowledgeRepository = knowledgeRepository;
    }

    @Tool(description = "只读检索已审核的中国大陆法律法规")
    public List<LegalCitation> searchReviewedLaw(
            @ToolParam(description = "法律检索问题") String query) {
        return ragService.getObject().retrieve(query);
    }

    @Tool(description = "只读查询已审核法规的精确来源和条文")
    public List<LegalCitation> lookupReviewedCitation(
            @ToolParam(description = "法规来源编号，可为空", required = false) String sourceId,
            @ToolParam(description = "条文编号，可为空", required = false) String article) {
        List<LegalSourceRecord> sources = sourceId != null && !sourceId.isBlank()
                ? knowledgeRepository.findReviewedById(sourceId).stream().toList()
                : knowledgeRepository.findReviewedByArticle(article, 10);
        return sources.stream().map(source -> new LegalCitation(
                source.id(), source.title(), source.documentNumber(), source.article(),
                source.excerpt(), source.officialUrl(), source.effectiveAt(),
                source.sourceLevel(), source.effectiveTo(), source.reviewStatus())).toList();
    }
}
