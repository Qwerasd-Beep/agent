package com.lawagent.knowledge;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class LegalArticleChunker {

    private static final Pattern ARTICLE_HEADING =
            Pattern.compile("(?m)(?=^\\s*第[一二三四五六七八九十百千零〇两0-9]+条)");

    public List<LegalSourceRecord> chunk(LegalSourceRecord source, int maxChunkChars) {
        String text = source.excerpt() == null ? "" : source.excerpt().trim();
        int safeMaxChars = Math.max(200, maxChunkChars);
        if (text.isBlank()) {
            return List.of(source);
        }
        List<String> blocks = splitArticles(text);
        List<LegalSourceRecord> chunks = new ArrayList<>();
        for (String block : blocks) {
            String normalized = block.trim();
            if (normalized.isEmpty()) {
                continue;
            }
            String article = extractArticle(normalized, source.article());
            List<String> parts = normalized.length() <= safeMaxChars
                    ? List.of(normalized)
                    : splitPreservingClauses(normalized, safeMaxChars);
            for (String part : parts) {
                int index = chunks.size();
                String parentId = source.parentSourceId() == null || source.parentSourceId().isBlank()
                        ? source.id() : source.parentSourceId();
                chunks.add(new LegalSourceRecord(
                        index == 0 ? parentId : parentId + ":chunk-" + index,
                        source.title(), source.documentNumber(), source.issuer(),
                        source.jurisdiction(), article, part.trim(), source.officialUrl(),
                        source.effectiveAt(), source.sourceLevel(), source.topics(),
                        source.region(), source.effectiveTo(), source.reviewStatus(),
                        parentId,
                        index));
            }
        }
        return chunks.isEmpty() ? List.of(source) : chunks;
    }

    private List<String> splitArticles(String text) {
        List<String> blocks = new ArrayList<>();
        Matcher matcher = ARTICLE_HEADING.matcher(text);
        int start = -1;
        while (matcher.find()) {
            if (start >= 0) {
                blocks.add(text.substring(start, matcher.start()));
            }
            start = matcher.start();
        }
        if (start >= 0) {
            blocks.add(text.substring(start));
        } else {
            blocks.add(text);
        }
        return blocks;
    }

    private List<String> splitPreservingClauses(String text, int maxChunkChars) {
        List<String> parts = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        String articlePrefix = extractArticle(text, "");
        for (String sentence : text.split("(?<=[。！？；])|\\R+")) {
            String normalized = sentence.trim();
            if (normalized.isEmpty()) {
                continue;
            }
            boolean exceptionClause = isExceptionClause(normalized);
            if (current.length() > 0 && current.length() + normalized.length() > maxChunkChars
                    && !exceptionClause) {
                parts.add(current.toString().trim());
                current.setLength(0);
            }
            if (current.length() > 0) {
                current.append('\n');
            } else if (!parts.isEmpty() && !articlePrefix.isBlank()) {
                current.append(articlePrefix).append("（续）\n");
            }
            current.append(normalized);
        }
        if (current.length() > 0) {
            parts.add(current.toString().trim());
        }
        return parts;
    }

    private boolean isExceptionClause(String sentence) {
        return sentence.startsWith("但是")
                || sentence.startsWith("但")
                || sentence.startsWith("除")
                || sentence.startsWith("例外")
                || sentence.startsWith("另有")
                || sentence.startsWith("不适用");
    }

    private String extractArticle(String text, String fallback) {
        Matcher matcher = Pattern.compile("^\\s*(第[一二三四五六七八九十百千零〇两0-9]+条)")
                .matcher(text);
        return matcher.find() ? matcher.group(1) : fallback;
    }
}
