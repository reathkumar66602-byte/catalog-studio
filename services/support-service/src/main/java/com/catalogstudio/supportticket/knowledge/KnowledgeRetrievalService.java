package com.catalogstudio.supportticket.knowledge;

import com.catalogstudio.support.config.SupportProperties;
import com.catalogstudio.supportticket.SupportedLocales;
import com.catalogstudio.supportticket.ai.OpenAiEmbeddingClient;
import com.catalogstudio.supportticket.entity.SupportKnowledgeArticle;
import com.catalogstudio.supportticket.repository.SupportKnowledgeArticleRepository;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeRetrievalService {

    private static final Map<String, List<String>> SYNONYMS = Map.ofEntries(
            Map.entry("trending", List.of("trending", "bestseller", "demand")),
            Map.entry("treding", List.of("trending")),
            Map.entry("tranding", List.of("trending")),
            Map.entry("trend", List.of("trending")),
            Map.entry("analysis", List.of("analysis", "analyze", "listing")),
            Map.entry("anaysis", List.of("analysis")),
            Map.entry("analyze", List.of("analysis")),
            Map.entry("ট্রেন্ড", List.of("trending")),
            Map.entry("ট্রেন্ডিং", List.of("trending")),
            Map.entry("ट्रेंड", List.of("trending")),
            Map.entry("ट्रेंडिंग", List.of("trending")),
            Map.entry("shoot", List.of("shoot", "photos")),
            Map.entry("photo", List.of("shoot", "photos")),
            Map.entry("wholesale", List.of("wholesale", "supplier", "gst", "live", "stock")),
            Map.entry("livestock", List.of("wholesale", "supplier", "live", "stock")),
            Map.entry("live", List.of("wholesale", "live", "stock")),
            Map.entry("extension", List.of("extension", "autofill")),
            Map.entry("calculator", List.of("calculator", "meesho", "profit", "margin", "commission")),
            Map.entry("profit", List.of("calculator", "profit", "margin", "meesho")),
            Map.entry("margin", List.of("calculator", "profit", "margin")),
            Map.entry("commission", List.of("calculator", "commission", "meesho")),
            Map.entry("rto", List.of("calculator", "rto", "return", "profit")),
            Map.entry("inventory", List.of("inventory", "stock")),
            Map.entry("billing", List.of("billing", "subscription", "plan")),
            Map.entry("label", List.of("labels", "crop", "shipping", "pdf", "merge")),
            Map.entry("labels", List.of("labels", "crop", "shipping", "pdf")),
            Map.entry("crop", List.of("crop", "labels", "shipping", "pdf")),
            Map.entry("merge", List.of("merge", "pdf", "labels")),
            Map.entry("shipping", List.of("shipping", "label", "crop", "pdf")),
            Map.entry("thermal", List.of("thermal", "label", "crop", "a4")),
            Map.entry("oms", List.of("orders", "oms", "courier")),
            Map.entry("khata", List.of("khata", "party", "udhaar", "ledger", "credit")),
            Map.entry("udhaar", List.of("udhaar", "khata", "party", "credit", "ledger")),
            Map.entry("party", List.of("party", "khata", "udhaar", "ledger", "buyer")),
            Map.entry("ledger", List.of("ledger", "khata", "stock", "udhaar")),
            Map.entry("credit", List.of("credit", "udhaar", "khata", "party")),
            Map.entry("encrypt", List.of("encrypt", "security", "bank", "password", "pan")),
            Map.entry("security", List.of("security", "encrypt", "password", "bank", "bill", "lock")),
            Map.entry("rotate", List.of("rotate", "bill", "key", "security")),
            Map.entry("vault", List.of("vault", "bill", "key", "security")),
            Map.entry("password", List.of("password", "security", "login")),
            Map.entry("सुरक्षा", List.of("security", "encrypt", "bank")),
            Map.entry("एन्क्रिप्ट", List.of("encrypt", "security", "bank"))
    );

    private static final Set<String> STOP = Set.of(
            "the", "and", "for", "with", "from", "that", "this", "have", "what", "how",
            "about", "please", "can", "we", "my", "me", "is", "of", "use", "using", "used",
            "to", "in", "on", "or", "do", "does", "did", "a", "an", "our", "your",
            "কি", "কী", "আমার", "আমাকে", "বলো", "বলুন",
            "क्या", "कैसे", "हम", "मेरा", "में");

    private final SupportKnowledgeArticleRepository articleRepository;
    private final KnowledgeChunkStore chunkStore;
    private final OpenAiEmbeddingClient embeddingClient;
    private final SupportProperties properties;

    /** @deprecated Prefer {@link #retrieve(String, String)} for grounded RAG. */
    @Transactional(readOnly = true)
    public String buildContext(String locale, String userMessage) {
        return retrieve(locale, userMessage).context();
    }

    @Transactional(readOnly = true)
    public RetrievalResult retrieve(String locale, String userMessage) {
        String loc = SupportedLocales.normalize(locale);
        Set<String> tokens = tokenize(userMessage);

        LinkedHashMap<String, RankedHit> hits = new LinkedHashMap<>();

        // 1) Semantic vector search over curated chunks (never codebase).
        double topSimilarity = mergeVectorHits(hits, loc, userMessage);
        if (hits.isEmpty() && !"en".equals(loc)) {
            topSimilarity = Math.max(topSimilarity, mergeVectorHits(hits, "en", userMessage));
        }

        // 2) Keyword/synonym boost (hybrid) — important for product slang like party khata.
        mergeKeywordHits(hits, loc, tokens);
        if (hits.isEmpty() && !"en".equals(loc)) {
            mergeKeywordHits(hits, "en", tokens);
        }

        if (hits.isEmpty()) {
            return RetrievalResult.empty();
        }

        List<RankedHit> ranked = new ArrayList<>(hits.values());
        ranked.sort(Comparator.comparingDouble(RankedHit::score).reversed());

        double best = ranked.getFirst().score();
        double minSimilarity = properties.support().ai().ragMinSimilarity();
        boolean grounded = best >= minSimilarity || ranked.getFirst().keywordBoost >= 2;

        List<RankedHit> selected = ranked.stream()
                .filter(h -> grounded || h.keywordBoost >= 2)
                .limit(4)
                .toList();
        if (selected.isEmpty()) {
            return RetrievalResult.empty();
        }

        String context = selected.stream()
                .map(h -> "### " + h.title + "\n" + h.content)
                .collect(Collectors.joining("\n\n"));
        List<String> titles = selected.stream().map(h -> h.title).distinct().toList();
        return new RetrievalResult(context, grounded, Math.max(topSimilarity, best), titles);
    }

    private double mergeVectorHits(LinkedHashMap<String, RankedHit> hits, String locale, String userMessage) {
        if (!properties.support().ai().ragEnabled() || !embeddingClient.available()) {
            return 0d;
        }
        try {
            float[] query = embeddingClient.embed(userMessage);
            int topK = Math.max(1, properties.support().ai().ragTopK());
            List<KnowledgeChunkStore.ScoredChunk> chunks = chunkStore.searchSimilar(locale, query, topK);
            double best = 0d;
            for (KnowledgeChunkStore.ScoredChunk chunk : chunks) {
                best = Math.max(best, chunk.similarity());
                String key = chunk.slug() + "::" + Integer.toHexString(chunk.content().hashCode());
                hits.merge(key, new RankedHit(chunk.title(), chunk.slug(), chunk.content(), chunk.similarity(), 0),
                        (a, b) -> a.score() >= b.score() ? a : b);
            }
            return best;
        } catch (Exception ex) {
            log.warn("Semantic KB retrieval failed; using keyword fallback: {}", ex.toString());
            return 0d;
        }
    }

    private void mergeKeywordHits(LinkedHashMap<String, RankedHit> hits, String locale, Set<String> tokens) {
        if (tokens.isEmpty()) {
            return;
        }
        LinkedHashSet<SupportKnowledgeArticle> matches = new LinkedHashSet<>();
        for (String token : tokens) {
            // Skip ultra-short noise that survived tokenization.
            if (token.length() < 3 && !token.equals("oms")) {
                continue;
            }
            matches.addAll(articleRepository.searchVerified(locale, token, PageRequest.of(0, 4)));
        }
        for (SupportKnowledgeArticle article : matches) {
            int boost = keywordScore(article, tokens);
            if (boost <= 0) {
                continue;
            }
            String content = nullToEmpty(article.getSummary()) + "\n" + nullToEmpty(article.getBody());
            // Keyword-only score scaled into similarity-like range for hybrid ranking.
            double score = Math.min(0.95, 0.35 + (boost * 0.12));
            String key = article.getSlug() + "::full";
            hits.merge(
                    key,
                    new RankedHit(article.getTitle(), article.getSlug(), content.trim(), score, boost),
                    (a, b) -> {
                        double mergedScore = Math.max(a.similarity, b.similarity) + Math.min(a.keywordBoost, b.keywordBoost) * 0.05;
                        int mergedBoost = Math.max(a.keywordBoost, b.keywordBoost);
                        String richer = a.content.length() >= b.content.length() ? a.content : b.content;
                        return new RankedHit(a.title, a.slug, richer, mergedScore, mergedBoost);
                    });
        }
    }

    private int keywordScore(SupportKnowledgeArticle article, Set<String> tokens) {
        String hay = (nullToEmpty(article.getTitle()) + " "
                + nullToEmpty(article.getSummary()) + " "
                + nullToEmpty(article.getTags()) + " "
                + nullToEmpty(article.getSlug()) + " "
                + nullToEmpty(article.getBody()))
                .toLowerCase(Locale.ROOT);
        int score = 0;
        for (String token : tokens) {
            if (hay.contains(token)) {
                score += switch (token) {
                    case "trending", "shoot", "khata", "udhaar", "party",
                         "crop", "calculator", "profit", "rto", "thermal" -> 3;
                    case "label", "labels", "merge", "shipping", "margin" -> 2;
                    default -> 1;
                };
            }
        }
        return score;
    }

    Set<String> tokenize(String message) {
        if (!StringUtils.hasText(message)) {
            return Set.of();
        }
        LinkedHashSet<String> raw = Arrays.stream(message.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+"))
                .filter(t -> t.length() >= 2)
                .filter(t -> !STOP.contains(t))
                .limit(12)
                .collect(Collectors.toCollection(LinkedHashSet::new));

        LinkedHashSet<String> expanded = new LinkedHashSet<>();
        for (String token : raw) {
            expanded.add(token);
            List<String> syn = SYNONYMS.get(token);
            if (syn != null) {
                expanded.addAll(syn);
            }
        }
        String lower = message.toLowerCase(Locale.ROOT);
        if (lower.contains("trending") || lower.contains("treding") || lower.contains("tranding")
                || lower.contains("ট্রেন্ড") || lower.contains("ट्रेंड")
                || lower.contains("bestseller") || lower.contains("best seller")) {
            expanded.add("trending");
            expanded.add("bestseller");
            expanded.add("demand");
        }
        if (lower.contains("product analysis") || lower.contains("anaysis") || lower.contains("analyse")
                || lower.contains("analyze")) {
            expanded.add("analysis");
        }
        if (lower.contains("label crop") || lower.contains("shipping label") || lower.contains("merge pdf")
                || lower.contains("label tools") || lower.contains("thermal")
                || (lower.contains("crop") && (lower.contains("label") || lower.contains("pdf") || lower.contains("meesho")
                || lower.contains("flipkart") || lower.contains("amazon")))) {
            expanded.add("labels");
            expanded.add("crop");
            expanded.add("shipping");
            expanded.add("pdf");
            expanded.add("merge");
        }
        if (lower.contains("profit calculator") || lower.contains("meesho calculator")
                || lower.contains("commission calculator") || lower.contains("margin calculator")
                || (lower.contains("calculator") && (lower.contains("profit") || lower.contains("meesho")
                || lower.contains("rto") || lower.contains("return")))) {
            expanded.add("calculator");
            expanded.add("profit");
            expanded.add("meesho");
            expanded.add("margin");
            expanded.add("rto");
        }
        if (lower.contains("live stock") || lower.contains("livestock") || lower.contains("live-stock")
                || lower.contains("লাইভ") || lower.contains("लाइव स्टॉक")) {
            expanded.add("wholesale");
            expanded.add("supplier");
            expanded.add("live");
            expanded.add("stock");
        }
        if (lower.contains("party khata") || lower.contains("khata") || lower.contains("udhaar")
                || lower.contains("उधार") || lower.contains("खाता")) {
            expanded.add("khata");
            expanded.add("party");
            expanded.add("udhaar");
            expanded.add("ledger");
            expanded.add("credit");
        }
        return expanded.stream().limit(20).collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private record RankedHit(String title, String slug, String content, double similarity, int keywordBoost) {
        double score() {
            return similarity + (keywordBoost * 0.04);
        }
    }
}
