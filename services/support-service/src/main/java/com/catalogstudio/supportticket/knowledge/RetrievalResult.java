package com.catalogstudio.supportticket.knowledge;

import java.util.List;

/** Curated RAG retrieval outcome — never includes application source code. */
public record RetrievalResult(
        String context,
        boolean grounded,
        double topSimilarity,
        List<String> articleTitles
) {
    public static RetrievalResult empty() {
        return new RetrievalResult("", false, 0d, List.of());
    }

    public boolean hasContext() {
        return context != null && !context.isBlank();
    }
}
