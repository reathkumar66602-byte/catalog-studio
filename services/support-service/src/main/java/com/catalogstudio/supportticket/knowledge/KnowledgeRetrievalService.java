package com.catalogstudio.supportticket.knowledge;

import com.catalogstudio.supportticket.SupportedLocales;
import com.catalogstudio.supportticket.entity.SupportKnowledgeArticle;
import com.catalogstudio.supportticket.repository.SupportKnowledgeArticleRepository;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class KnowledgeRetrievalService {

    private static final Map<String, List<String>> SYNONYMS = Map.ofEntries(
            Map.entry("trending", List.of("trending", "bestseller", "demand")),
            Map.entry("trend", List.of("trending")),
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
            Map.entry("calculator", List.of("calculator", "meesho")),
            Map.entry("inventory", List.of("inventory", "stock")),
            Map.entry("billing", List.of("billing", "subscription", "plan")),
            Map.entry("label", List.of("labels", "crop")),
            Map.entry("oms", List.of("orders", "oms", "courier"))
    );

    private final SupportKnowledgeArticleRepository articleRepository;

    @Transactional(readOnly = true)
    public String buildContext(String locale, String userMessage) {
        String loc = SupportedLocales.normalize(locale);
        Set<String> tokens = tokenize(userMessage);
        if (tokens.isEmpty()) {
            return "";
        }
        LinkedHashSet<SupportKnowledgeArticle> matches = new LinkedHashSet<>();
        for (String token : tokens) {
            matches.addAll(articleRepository.searchVerified(loc, token, PageRequest.of(0, 4)));
        }
        if (matches.isEmpty() && !"en".equals(loc)) {
            for (String token : tokens) {
                matches.addAll(articleRepository.searchVerified("en", token, PageRequest.of(0, 4)));
            }
        }
        if (matches.isEmpty()) {
            return "";
        }

        // Prefer articles that match more query tokens (so "trending products" ranks trending over generic products/shoot).
        List<SupportKnowledgeArticle> ranked = new ArrayList<>(matches);
        ranked.sort(Comparator.comparingInt((SupportKnowledgeArticle a) -> score(a, tokens)).reversed());

        return ranked.stream()
                .limit(4)
                .map(a -> "### " + a.getTitle() + "\n" + nullToEmpty(a.getSummary()) + "\n" + a.getBody())
                .collect(Collectors.joining("\n\n"));
    }

    private int score(SupportKnowledgeArticle article, Set<String> tokens) {
        String hay = ((nullToEmpty(article.getTitle()) + " "
                + nullToEmpty(article.getSummary()) + " "
                + nullToEmpty(article.getTags()) + " "
                + nullToEmpty(article.getSlug()))
                .toLowerCase(Locale.ROOT));
        int score = 0;
        for (String token : tokens) {
            if (hay.contains(token)) {
                score += token.equals("trending") || token.equals("shoot") ? 3 : 1;
            }
        }
        return score;
    }

    private Set<String> tokenize(String message) {
        if (!StringUtils.hasText(message)) {
            return Set.of();
        }
        // Letters from any script (Bengali, Hindi, etc.) plus digits — not ASCII-only.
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
        // Phrase boost: English/Indic trending mentions even inside longer text
        String lower = message.toLowerCase(Locale.ROOT);
        if (lower.contains("trending") || lower.contains("ট্রেন্ড") || lower.contains("ट्रेंड")) {
            expanded.add("trending");
        }
        if (lower.contains("live stock") || lower.contains("livestock") || lower.contains("live-stock")
                || lower.contains("লাইভ") || lower.contains("लाइव स्टॉक")) {
            expanded.add("wholesale");
            expanded.add("supplier");
            expanded.add("live");
            expanded.add("stock");
        }
        return expanded.stream().limit(16).collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private static final Set<String> STOP = Set.of(
            "the", "and", "for", "with", "from", "that", "this", "have", "what", "how",
            "about", "please", "কি", "কী", "আমার", "আমাকে", "বলো", "বলুন");

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
