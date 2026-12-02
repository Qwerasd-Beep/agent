package com.lawagent.knowledge;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Component
public class LegalMetadataEnricher {

    private static final Map<String, List<String>> CONTROLLED_TOPICS = Map.of(
            "劳动", List.of("劳动关系", "劳动合同", "劳动报酬", "社会保险"),
            "合同", List.of("合同履行", "违约责任", "合同解除"),
            "婚姻", List.of("婚姻家庭", "夫妻关系", "离婚"),
            "消费", List.of("消费者权益", "消费欺诈", "商品服务"),
            "侵权", List.of("侵权责任", "损害赔偿"),
            "诉讼", List.of("诉讼程序", "诉讼时效")
    );

    public LegalSourceRecord enrich(LegalSourceRecord source) {
        String text = String.join(" ",
                nullSafe(source.title()), nullSafe(source.excerpt()), nullSafe(source.article()));
        Set<String> topics = new LinkedHashSet<>(
                source.topics() == null ? List.of() : source.topics());
        CONTROLLED_TOPICS.forEach((trigger, values) -> {
            if (text.contains(trigger)) {
                topics.addAll(values);
            }
        });
        String level = source.sourceLevel() == null || source.sourceLevel().isBlank()
                ? detectLevel(source.title())
                : source.sourceLevel();
        String region = source.region() == null || source.region().isBlank()
                ? source.jurisdiction()
                : source.region();
        String reviewStatus = source.reviewStatus() == null || source.reviewStatus().isBlank()
                ? "REVIEWED"
                : source.reviewStatus();
        String parentId = source.parentSourceId() == null || source.parentSourceId().isBlank()
                ? source.id()
                : source.parentSourceId();
        return new LegalSourceRecord(source.id(), source.title(), source.documentNumber(),
                source.issuer(), source.jurisdiction(), source.article(), source.excerpt(),
                source.officialUrl(), source.effectiveAt(), level, new ArrayList<>(topics),
                region, source.effectiveTo(), reviewStatus, parentId, source.chunkIndex());
    }

    private String detectLevel(String title) {
        String value = nullSafe(title).toLowerCase(Locale.ROOT);
        if (value.contains("司法解释")) {
            return "JUDICIAL_INTERPRETATION";
        }
        if (value.contains("条例")) {
            return "ADMINISTRATIVE_REGULATION";
        }
        if (value.contains("办法") || value.contains("规定")) {
            return "DEPARTMENT_RULE";
        }
        return "LAW";
    }

    private String nullSafe(String value) {
        return value == null ? "" : value;
    }
}
