package com.lawagent.tools;

import com.lawagent.knowledge.LegalCitation;
import com.lawagent.knowledge.LegalKnowledgeRepository;
import com.lawagent.knowledge.LegalSourceRecord;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

import java.util.List;

public class LegalCitationLookupTool {

    private final LegalKnowledgeRepository knowledgeRepository;

    public LegalCitationLookupTool(LegalKnowledgeRepository knowledgeRepository) {
        this.knowledgeRepository = knowledgeRepository;
    }

    @Tool(description = "按已审核法规来源编号或条文精确查找引用，不访问互联网")
    public List<LegalCitation> lookupReviewedCitation(
            @ToolParam(description = "法规来源编号，可为空", required = false) String sourceId,
            @ToolParam(description = "条文编号，例如第五百七十七条，可为空", required = false) String article) {
        List<LegalSourceRecord> records = sourceId != null && !sourceId.isBlank()
                ? knowledgeRepository.findReviewedById(sourceId).stream().toList()
                : knowledgeRepository.findReviewedByArticle(article, 10);
        return records.stream().map(this::toCitation).toList();
    }

    private LegalCitation toCitation(LegalSourceRecord source) {
        return new LegalCitation(source.id(), source.title(), source.documentNumber(),
                source.article(), source.excerpt(), source.officialUrl(), source.effectiveAt(),
                source.sourceLevel(), source.effectiveTo(), source.reviewStatus());
    }
}
