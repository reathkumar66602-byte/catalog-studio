package com.catalogstudio.supportticket.knowledge;

import com.catalogstudio.support.config.SupportProperties;
import com.catalogstudio.supportticket.SupportedLocales;
import com.catalogstudio.supportticket.ai.OpenAiEmbeddingClient;
import com.catalogstudio.supportticket.ai.SupportTextNormalizer;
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
            Map.entry("bestseller", List.of("trending", "bestseller", "demand")),
            Map.entry("analysis", List.of("analysis", "analyze", "listing")),
            Map.entry("analyze", List.of("analysis", "analyze", "listing")),
            Map.entry("shoot", List.of("shoot", "photos", "catalog")),
            Map.entry("photo", List.of("shoot", "photos")),
            Map.entry("wholesale", List.of("wholesale", "supplier", "gst", "live", "stock")),
            Map.entry("supplier", List.of("supplier", "wholesale", "store")),
            Map.entry("store", List.of("store", "supplier")),
            Map.entry("live", List.of("wholesale", "live", "stock")),
            Map.entry("manual", List.of("manual", "offline", "bill")),
            Map.entry("offline", List.of("manual", "offline", "bill")),
            Map.entry("chrome", List.of("chrome", "extension", "autofill")),
            Map.entry("extension", List.of("extension", "chrome", "autofill")),
            Map.entry("autofill", List.of("extension", "autofill", "meesho")),
            Map.entry("calculator", List.of("calculator", "meesho", "profit", "margin", "commission")),
            Map.entry("profit", List.of("calculator", "profit", "margin", "meesho")),
            Map.entry("margin", List.of("calculator", "profit", "margin")),
            Map.entry("commission", List.of("calculator", "commission", "meesho")),
            Map.entry("rto", List.of("calculator", "rto", "return", "profit")),
            Map.entry("inventory", List.of("inventory", "stock", "variant")),
            Map.entry("central", List.of("central", "inventory", "oms")),
            Map.entry("billing", List.of("billing", "subscription", "plan")),
            Map.entry("subscription", List.of("subscription", "plan", "cashfree")),
            Map.entry("label", List.of("labels", "crop", "shipping", "pdf", "merge")),
            Map.entry("labels", List.of("labels", "crop", "shipping", "pdf")),
            Map.entry("crop", List.of("crop", "labels", "shipping", "pdf")),
            Map.entry("merge", List.of("merge", "pdf", "labels")),
            Map.entry("shipping", List.of("shipping", "label", "crop", "pdf")),
            Map.entry("thermal", List.of("thermal", "label", "crop", "a4")),
            Map.entry("oms", List.of("orders", "oms", "courier")),
            Map.entry("courier", List.of("oms", "courier", "shiprocket", "delhivery")),
            Map.entry("khata", List.of("khata", "party", "udhaar", "ledger", "credit")),
            Map.entry("udhaar", List.of("udhaar", "khata", "party", "credit", "ledger")),
            Map.entry("party", List.of("party", "khata", "udhaar", "ledger", "buyer")),
            Map.entry("ledger", List.of("ledger", "khata", "stock", "udhaar")),
            Map.entry("credit", List.of("credit", "udhaar", "khata", "party")),
            Map.entry("secret", List.of("secret", "bill", "key", "lock", "security")),
            Map.entry("key", List.of("key", "bill", "lock", "security", "rotate")),
            Map.entry("lock", List.of("lock", "bill", "key", "security")),
            Map.entry("encrypt", List.of("encrypt", "security", "bank", "password", "pan")),
            Map.entry("security", List.of("security", "encrypt", "password", "bank", "bill", "lock")),
            Map.entry("rotate", List.of("rotate", "bill", "key", "security")),
            Map.entry("recovery", List.of("recovery", "bill", "key", "security")),
            Map.entry("vault", List.of("vault", "bill", "key", "security")),
            Map.entry("password", List.of("password", "security", "login")),
            Map.entry("staff", List.of("staff", "team", "store", "seat", "role")),
            Map.entry("team", List.of("team", "staff", "store", "manager", "clerk")),
            Map.entry("seat", List.of("seat", "staff", "team", "store")),
            Map.entry("seats", List.of("seat", "staff", "team", "store")),
            Map.entry("user", List.of("user", "staff", "team", "store")),
            Map.entry("users", List.of("users", "staff", "team", "store")),
            Map.entry("manager", List.of("manager", "team", "staff")),
            Map.entry("clerk", List.of("clerk", "team", "staff")),
            Map.entry("gstr", List.of("gstr", "gst", "bills", "excel")),
            Map.entry("analytics", List.of("analytics", "revenue", "aov", "graph")),
            Map.entry("campaign", List.of("campaign", "promo", "whatsapp", "sms")),
            Map.entry("referral", List.of("referral", "refer", "coupon")),
            Map.entry("refer", List.of("refer", "referral", "coupon")),
            Map.entry("tutorial", List.of("tutorial", "guide", "video"))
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
        // Enrich semantic query with typo-corrected canonical keywords when user has misspellings.
        String semanticQuery = buildSemanticQuery(userMessage, tokens);

        LinkedHashMap<String, RankedHit> hits = new LinkedHashMap<>();

        // 1) Semantic vector search over curated chunks (never codebase).
        double topSimilarity = mergeVectorHits(hits, loc, semanticQuery);
        if (hits.isEmpty() && !"en".equals(loc)) {
            topSimilarity = Math.max(topSimilarity, mergeVectorHits(hits, "en", semanticQuery));
        }

        // 2) Typo-corrected keyword/synonym boost (hybrid) — essential for product slang & typos.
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

    private String buildSemanticQuery(String userMessage, Set<String> normalizedTokens) {
        if (!StringUtils.hasText(userMessage)) {
            return "";
        }
        if (normalizedTokens.isEmpty()) {
            return userMessage;
        }
        String hint = normalizedTokens.stream().limit(10).collect(Collectors.joining(" "));
        return userMessage + " (" + hint + ")";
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
            if (token.length() < 3 && !token.equals("oms") && !token.equals("a4")) {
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
                        double mergedScore = Math.max(a.similarity, b.similarity)
                                + Math.min(a.keywordBoost, b.keywordBoost) * 0.05;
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
                         "crop", "calculator", "profit", "rto", "thermal",
                         "manual", "offline", "extension", "autofill", "chrome",
                         "oms", "secret", "vault", "gstr", "analytics", "campaign",
                         "referral", "gstin", "central" -> 3;
                    case "label", "labels", "merge", "shipping", "margin",
                         "inventory", "supplier", "store", "staff", "team",
                         "seat", "clerk", "manager", "security", "key", "lock",
                         "rotate", "recovery", "courier", "bill", "bills" -> 2;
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
        SupportTextNormalizer.NormalizedQuery normalized = SupportTextNormalizer.normalize(message);
        LinkedHashSet<String> expanded = new LinkedHashSet<>();

        // 1) Add typo-corrected canonical domain tokens FIRST (highest retrieval signal).
        for (String canonical : normalized.canonicalTokens()) {
            expanded.add(canonical);
            List<String> syn = SYNONYMS.get(canonical);
            if (syn != null) {
                expanded.addAll(syn);
            }
        }

        // 2) Add remaining raw non-stop tokens (e.g., exact article slugs, Indic words, SKUs).
        Arrays.stream(message.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{M}\\p{N}]+"))
                .filter(t -> t.length() >= 2)
                .filter(t -> !STOP.contains(t))
                .limit(12)
                .forEach(token -> {
                    expanded.add(token);
                    List<String> syn = SYNONYMS.get(token);
                    if (syn != null) {
                        expanded.addAll(syn);
                    }
                });

        return expanded.stream().limit(24).collect(Collectors.toCollection(LinkedHashSet::new));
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
