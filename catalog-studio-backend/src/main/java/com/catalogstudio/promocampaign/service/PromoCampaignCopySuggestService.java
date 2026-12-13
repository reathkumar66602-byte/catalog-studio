package com.catalogstudio.promocampaign.service;

import com.catalogstudio.ai.AIProvider;
import com.catalogstudio.ai.AiProviderResolver;
import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.config.CatalogStudioProperties;
import com.catalogstudio.promocampaign.dto.PromoCopySuggestRequest;
import com.catalogstudio.promocampaign.dto.PromoCopySuggestResponse;
import com.catalogstudio.promocampaign.dto.PromoCopySuggestResponse.Suggestion;
import com.catalogstudio.security.SecurityUtils;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Slf4j
@Service
@RequiredArgsConstructor
public class PromoCampaignCopySuggestService {

    private static final int SUGGESTION_COUNT = 4;
    private static final int DAILY_LIMIT_PER_USER = 40;
    private static final int TITLE_MAX = 120;
    private static final int DESCRIPTION_MAX = 800;
    private static final int CTA_MAX = 40;

    private final CatalogStudioProperties properties;
    private final ObjectMapper objectMapper;

    private final ConcurrentHashMap<String, AtomicInteger> dailyUsage = new ConcurrentHashMap<>();

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    public PromoCopySuggestResponse suggest(PromoCopySuggestRequest request) {
        Long userId = SecurityUtils.currentUserId();
        if (userId == null) {
            throw ApiException.unauthorized("Sign in required");
        }
        enforceDailyLimit(userId);

        String kind = trim(request.kind());
        String draftTitle = trim(request.draftTitle());
        String draftDescription = trim(request.draftDescription());
        String ctaText = firstNonBlank(trim(request.ctaText()), "Shop now");
        boolean hasImage = Boolean.TRUE.equals(request.hasImage());
        boolean hasLink = Boolean.TRUE.equals(request.hasLink())
                || StringUtils.hasText(trim(request.landingPageUrl()));

        if (!StringUtils.hasText(kind) && !StringUtils.hasText(draftTitle) && !StringUtils.hasText(draftDescription)) {
            throw ApiException.badRequest("Enter an offer title or message first, then ask for suggestions.");
        }

        AIProvider provider = AiProviderResolver.resolve(properties.ai().provider(), properties.ai().apiKey());
        if (provider == AIProvider.OPENAI || provider == AIProvider.GEMINI) {
            try {
                List<Suggestion> ai = callModel(provider, kind, draftTitle, draftDescription, ctaText, hasImage, hasLink);
                List<Suggestion> normalized = normalizeList(ai, kind, draftTitle, draftDescription, ctaText, hasImage, hasLink);
                return new PromoCopySuggestResponse(
                        normalized,
                        provider.name().toLowerCase(),
                        "Pick one suggestion. Image and link stay in their own fields — only the words are rewritten.");
            } catch (ApiException ex) {
                log.warn("Promo copy AI failed userId={} status={}: {}", userId, ex.getStatus(), ex.getMessage());
            } catch (Exception ex) {
                log.warn("Promo copy AI failed userId={}: {}", userId, ex.toString());
            }
        }

        return new PromoCopySuggestResponse(
                templateSuggestions(kind, draftTitle, draftDescription, ctaText, hasImage, hasLink),
                "template",
                "AI was unavailable, so we filled 4 professional templates from your draft. Edit freely after picking one.");
    }

    private void enforceDailyLimit(Long userId) {
        String key = LocalDate.now(ZoneOffset.UTC) + ":" + userId;
        AtomicInteger counter = dailyUsage.computeIfAbsent(key, ignored -> new AtomicInteger(0));
        int used = counter.incrementAndGet();
        if (used > DAILY_LIMIT_PER_USER) {
            throw ApiException.tooManyRequests(
                    "Daily AI suggestion limit reached (" + DAILY_LIMIT_PER_USER + "). Try again tomorrow.");
        }
        // Light cleanup of previous days
        if (dailyUsage.size() > 5_000) {
            String todayPrefix = LocalDate.now(ZoneOffset.UTC) + ":";
            dailyUsage.keySet().removeIf(k -> !k.startsWith(todayPrefix));
        }
    }

    private List<Suggestion> callModel(
            AIProvider provider,
            String kind,
            String draftTitle,
            String draftDescription,
            String ctaText,
            boolean hasImage,
            boolean hasLink
    ) throws Exception {
        String prompt = buildPrompt(kind, draftTitle, draftDescription, ctaText, hasImage, hasLink);
        String raw = provider == AIProvider.GEMINI ? callGemini(prompt) : callOpenAi(prompt);
        return parseSuggestions(raw);
    }

    private String buildPrompt(
            String kind,
            String draftTitle,
            String draftDescription,
            String ctaText,
            boolean hasImage,
            boolean hasLink
    ) {
        return """
                You rewrite rough wholesale promotional drafts into professional Email/WhatsApp copy for Indian B2B sellers on Catalog Studio.
                Return ONLY valid JSON with this shape:
                {"suggestions":[{"title":"...","description":"...","ctaText":"..."}, ... exactly 4 items]}

                Rules:
                - Preserve the seller's intent. Do not invent discounts, coupons, prices, or fake deadlines.
                - Titles: short, clear, max 80 characters.
                - Descriptions: 2-4 sentences, professional English, max 500 characters. Hinglish/Hindi input is OK; prefer clear English output.
                - Do NOT put raw URLs, phone numbers, or image filenames in title or description.
                - CTA button text stays short (e.g. Shop now, Open catalogue). Prefer the seller CTA when sensible.
                - If hasImage=true, you may say buyers can see product photos in the message — do not describe imaginary photo details.
                - If hasLink=true, invite them to tap the button (use the CTA wording). Do not paste the URL.
                - Audience is wholesale retailers/partners, not end consumers.
                - SMS/DLT templates are out of scope — this is Email/WhatsApp only.

                Input:
                kind=""" + blankAsDash(kind)
                + "\ndraftTitle=" + blankAsDash(draftTitle)
                + "\ndraftDescription=" + blankAsDash(draftDescription)
                + "\nctaText=" + blankAsDash(ctaText)
                + "\nhasImage=" + hasImage
                + "\nhasLink=" + hasLink
                + "\n";
    }

    private String callOpenAi(String prompt) throws Exception {
        if (!StringUtils.hasText(properties.ai().apiKey())) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "AI_API_KEY is not configured");
        }
        ObjectNode body = objectMapper.createObjectNode();
        body.put("model", StringUtils.hasText(properties.ai().model()) ? properties.ai().model() : "gpt-4o-mini");
        body.put("temperature", 0.55);
        body.putObject("response_format").put("type", "json_object");
        ArrayNode messages = body.putArray("messages");
        messages.addObject().put("role", "system").put("content",
                "You are a concise wholesale e-commerce campaign copywriter. Output JSON only.");
        messages.addObject().put("role", "user").put("content", prompt);

        HttpRequest httpRequest = HttpRequest.newBuilder()
                .uri(URI.create("https://api.openai.com/v1/chat/completions"))
                .timeout(Duration.ofSeconds(Math.max(properties.ai().timeoutSeconds(), 30)))
                .header("Authorization", "Bearer " + properties.ai().apiKey().trim())
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                .build();
        HttpResponse<String> response = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() >= 400) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "AI provider request failed");
        }
        JsonNode root = objectMapper.readTree(response.body() == null ? "{}" : response.body());
        String text = root.path("choices").path(0).path("message").path("content").asText("");
        if (!StringUtils.hasText(text)) {
            throw ApiException.badRequest("AI returned empty copy");
        }
        return text;
    }

    private String callGemini(String prompt) throws Exception {
        if (!StringUtils.hasText(properties.ai().apiKey())) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "AI_API_KEY is not configured for Gemini");
        }
        String model = AiProviderResolver.geminiModel(properties.ai().model());
        Map<String, Object> body = Map.of(
                "contents", List.of(Map.of("parts", List.of(Map.of("text", prompt)))),
                "generationConfig", Map.of(
                        "temperature", 0.55,
                        "responseMimeType", "application/json"
                )
        );
        HttpRequest httpRequest = HttpRequest.newBuilder()
                .uri(URI.create("https://generativelanguage.googleapis.com/v1beta/models/"
                        + model + ":generateContent?key=" + properties.ai().apiKey().trim()))
                .timeout(Duration.ofSeconds(Math.max(properties.ai().timeoutSeconds(), 30)))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                .build();
        HttpResponse<String> response = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() >= 400) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "AI provider request failed");
        }
        JsonNode root = objectMapper.readTree(response.body() == null ? "{}" : response.body());
        String text = root.path("candidates").path(0).path("content").path("parts").path(0).path("text").asText("");
        if (!StringUtils.hasText(text)) {
            throw ApiException.badRequest("AI returned empty copy");
        }
        return text;
    }

    private List<Suggestion> parseSuggestions(String raw) throws Exception {
        String json = extractJsonObject(raw);
        JsonNode root = objectMapper.readTree(json);
        JsonNode arr = root.path("suggestions");
        if (!arr.isArray()) {
            throw ApiException.badRequest("AI returned invalid JSON");
        }
        List<Suggestion> out = new ArrayList<>();
        for (JsonNode node : arr) {
            String title = trim(node.path("title").asText(null));
            String description = trim(node.path("description").asText(null));
            String cta = trim(node.path("ctaText").asText(null));
            if (!StringUtils.hasText(title) || !StringUtils.hasText(description)) {
                continue;
            }
            out.add(new Suggestion(clip(title, TITLE_MAX), clip(description, DESCRIPTION_MAX),
                    clip(firstNonBlank(cta, "Shop now"), CTA_MAX)));
            if (out.size() >= SUGGESTION_COUNT) {
                break;
            }
        }
        return out;
    }

    private List<Suggestion> normalizeList(
            List<Suggestion> ai,
            String kind,
            String draftTitle,
            String draftDescription,
            String ctaText,
            boolean hasImage,
            boolean hasLink
    ) {
        List<Suggestion> out = new ArrayList<>();
        if (ai != null) {
            for (Suggestion item : ai) {
                if (item == null || !StringUtils.hasText(item.title()) || !StringUtils.hasText(item.description())) {
                    continue;
                }
                out.add(new Suggestion(
                        clip(stripUrls(item.title()), TITLE_MAX),
                        clip(stripUrls(item.description()), DESCRIPTION_MAX),
                        clip(firstNonBlank(item.ctaText(), ctaText), CTA_MAX)));
                if (out.size() >= SUGGESTION_COUNT) {
                    return out;
                }
            }
        }
        for (Suggestion fallback : templateSuggestions(kind, draftTitle, draftDescription, ctaText, hasImage, hasLink)) {
            boolean duplicate = out.stream().anyMatch(existing ->
                    existing.title().equalsIgnoreCase(fallback.title()));
            if (!duplicate) {
                out.add(fallback);
            }
            if (out.size() >= SUGGESTION_COUNT) {
                break;
            }
        }
        return out;
    }

    private List<Suggestion> templateSuggestions(
            String kind,
            String draftTitle,
            String draftDescription,
            String ctaText,
            boolean hasImage,
            boolean hasLink
    ) {
        String topic = topicLabel(kind, draftTitle, draftDescription);
        String imageBit = hasImage
                ? " Product photos are included in this message."
                : "";
        String linkBit = hasLink
                ? " Tap " + ctaText + " to open the catalogue."
                : " Reply or visit your catalogue for rates.";

        String baseBody = StringUtils.hasText(draftDescription)
                ? polishPlain(draftDescription)
                : "Our " + topic.toLowerCase() + " is live for wholesale partners. Browse fresh stock and updated rates."
                        + imageBit + linkBit;

        return List.of(
                new Suggestion(
                        clip(firstNonBlank(draftTitle, topic), TITLE_MAX),
                        clip(baseBody, DESCRIPTION_MAX),
                        ctaText),
                new Suggestion(
                        clip("New " + topic + " — Wholesale", TITLE_MAX),
                        clip("We've launched a new " + topic.toLowerCase()
                                + " for retailers. Check styles, availability, and wholesale pricing in one place."
                                + imageBit + linkBit, DESCRIPTION_MAX),
                        ctaText),
                new Suggestion(
                        clip(topic + " Is Live Today", TITLE_MAX),
                        clip("Good news for store owners: our latest " + topic.toLowerCase()
                                + " is now available. Review the offer and place orders faster."
                                + imageBit + linkBit, DESCRIPTION_MAX),
                        ctaText),
                new Suggestion(
                        clip("Wholesale update: " + topic, TITLE_MAX),
                        clip("Sharing a professional wholesale update on our " + topic.toLowerCase()
                                + ". See the details and explore current deals with your partners."
                                + imageBit + linkBit, DESCRIPTION_MAX),
                        ctaText)
        );
    }

    private static String topicLabel(String kind, String draftTitle, String draftDescription) {
        if (StringUtils.hasText(draftTitle)) {
            return clip(draftTitle, 60);
        }
        if (StringUtils.hasText(kind)) {
            return switch (kind.trim().toUpperCase()) {
                case "NEWLY_LAUNCH_PRODUCT", "NEW_COMPANY", "NEW_SUPPLIER" -> "Catalogue Launch";
                case "STORE_FLAT_DISCOUNT", "SPECIAL_OFFER", "SEASONAL_OFFER", "FESTIVAL_SEASONAL" -> "Store Offer";
                case "PRODUCT_PROMOTION", "SUPPLIER_PRODUCT" -> "Product Promotion";
                case "STORE_PROMOTION" -> "Store Promotion";
                case "GENERAL_ANNOUNCEMENT" -> "Catalogue Announcement";
                default -> "Catalogue Offer";
            };
        }
        if (StringUtils.hasText(draftDescription)) {
            String first = draftDescription.trim().split("[.\\n]")[0].trim();
            return clip(first.isBlank() ? "Catalogue Offer" : first, 60);
        }
        return "Catalogue Offer";
    }

    private static String polishPlain(String draft) {
        String cleaned = draft.replaceAll("\\s+", " ").trim();
        if (cleaned.isEmpty()) {
            return cleaned;
        }
        char first = cleaned.charAt(0);
        if (Character.isLetter(first) && Character.isLowerCase(first)) {
            cleaned = Character.toUpperCase(first) + cleaned.substring(1);
        }
        if (!cleaned.endsWith(".") && !cleaned.endsWith("!") && !cleaned.endsWith("?")) {
            cleaned = cleaned + ".";
        }
        return cleaned;
    }

    private static String extractJsonObject(String raw) {
        String text = raw == null ? "" : raw.trim();
        if (text.startsWith("```")) {
            int start = text.indexOf('{');
            int end = text.lastIndexOf('}');
            if (start >= 0 && end > start) {
                return text.substring(start, end + 1);
            }
        }
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start >= 0 && end > start) {
            return text.substring(start, end + 1);
        }
        return text;
    }

    private static String stripUrls(String value) {
        if (value == null) {
            return "";
        }
        return value
                .replaceAll("(?i)https?://\\S+", "")
                .replaceAll("\\s{2,}", " ")
                .trim();
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private static String blankAsDash(String value) {
        return StringUtils.hasText(value) ? value : "-";
    }

    private static String firstNonBlank(String primary, String fallback) {
        return StringUtils.hasText(primary) ? primary : fallback;
    }

    private static String clip(String value, int max) {
        String text = value == null ? "" : value.trim();
        if (text.length() <= max) {
            return text;
        }
        return text.substring(0, max).trim();
    }
}
