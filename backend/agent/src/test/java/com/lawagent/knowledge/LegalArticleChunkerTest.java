package com.lawagent.knowledge;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LegalArticleChunkerTest {

    private final LegalArticleChunker chunker = new LegalArticleChunker();

    @Test
    void shouldKeepButClauseWithTheRuleItLimits() {
        String mainRule = "当事人应当履行已经发生法律效力的判决、裁定。".repeat(8);
        String exception = "但是，当事人能够证明存在不可抗力或者正当理由的，可以在障碍消除后依法主张权利。"
                + "具体期限仍需核对送达材料和适用法律。";
        LegalSourceRecord source = source(mainRule + exception);

        List<LegalSourceRecord> chunks = chunker.chunk(source, 200);

        assertTrue(chunks.stream().anyMatch(chunk ->
                        chunk.excerpt().contains("不可抗力") && chunk.excerpt().contains("判决")),
                "但书不能脱离它所限制的主句单独进入检索片段");
        assertTrue(chunks.stream().allMatch(chunk -> "第五百零九条".equals(chunk.article())));
    }

    @Test
    void shouldGiveFirstChunkTheStableSourceId() {
        LegalSourceRecord source = source("当事人应当按照约定履行义务。");

        List<LegalSourceRecord> chunks = chunker.chunk(source, 1000);

        assertEquals(1, chunks.size());
        assertEquals(source.id(), chunks.get(0).id());
        assertEquals(source.id(), chunks.get(0).parentSourceId());
    }

    private LegalSourceRecord source(String text) {
        return new LegalSourceRecord(
                "civil-code-509", "中华人民共和国民法典", "主席令第四十五号",
                "全国人民代表大会", "中国大陆", "第五百零九条", text,
                "https://www.gov.cn/test", "2021-01-01", "LAW",
                List.of("合同履行"), "全国", null, "REVIEWED", null, 0);
    }
}
