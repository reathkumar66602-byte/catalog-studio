package com.catalogstudio.supportticket.knowledge;

import com.catalogstudio.supportticket.entity.SupportKnowledgeArticle;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/** Splits curated KB articles into short seller-language chunks for embedding. */
@Component
public class KnowledgeChunker {

    private static final int TARGET_CHARS = 900;
    private static final int OVERLAP_CHARS = 120;

    public List<String> chunk(SupportKnowledgeArticle article) {
        List<String> chunks = new ArrayList<>();
        String header = "Title: " + nullToEmpty(article.getTitle());
        if (StringUtils.hasText(article.getSummary())) {
            header += "\nSummary: " + article.getSummary().trim();
        }
        if (StringUtils.hasText(article.getTags())) {
            header += "\nTags: " + article.getTags().trim();
        }
        chunks.add(header);

        String body = nullToEmpty(article.getBody()).trim();
        if (!StringUtils.hasText(body)) {
            return chunks;
        }

        String[] paragraphs = body.split("\\n\\s*\\n");
        StringBuilder current = new StringBuilder();
        for (String paragraph : paragraphs) {
            String part = paragraph.trim();
            if (part.isEmpty()) {
                continue;
            }
            if (current.length() == 0) {
                current.append(part);
                continue;
            }
            if (current.length() + 2 + part.length() <= TARGET_CHARS) {
                current.append("\n\n").append(part);
            } else {
                chunks.add(current.toString());
                String overlap = tail(current.toString(), OVERLAP_CHARS);
                current = new StringBuilder();
                if (StringUtils.hasText(overlap)) {
                    current.append(overlap).append("\n\n");
                }
                current.append(part);
            }
        }
        if (current.length() > 0) {
            chunks.add(current.toString());
        }

        // Hard-split any oversize chunk.
        List<String> normalized = new ArrayList<>();
        for (String chunk : chunks) {
            if (chunk.length() <= TARGET_CHARS * 2) {
                normalized.add(chunk);
            } else {
                for (int i = 0; i < chunk.length(); i += TARGET_CHARS - OVERLAP_CHARS) {
                    int end = Math.min(chunk.length(), i + TARGET_CHARS);
                    normalized.add(chunk.substring(i, end));
                    if (end >= chunk.length()) {
                        break;
                    }
                }
            }
        }
        return normalized;
    }

    private static String tail(String value, int max) {
        if (value.length() <= max) {
            return value;
        }
        return value.substring(value.length() - max);
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
