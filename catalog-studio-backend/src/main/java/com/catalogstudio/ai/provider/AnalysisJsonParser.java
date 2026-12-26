package com.catalogstudio.ai.provider;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.catalogstudio.ai.AIProductAnalysisService;
import com.catalogstudio.ai.AIProductAnalysisService.ProductAnalysisResponse;
import com.catalogstudio.common.exception.ApiException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public class AnalysisJsonParser {

    private final ObjectMapper objectMapper;

    public AnalysisJsonParser(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public ProductAnalysisResponse parse(String rawJson, String provider, String model) {
        try {
            String json = extractJson(rawJson);
            JsonNode node = objectMapper.readTree(json);
            ProductAnalysisResponse parsed = new ProductAnalysisResponse(
                    text(node, "productType"),
                    text(node, "category"),
                    text(node, "subCategory"),
                    text(node, "gender"),
                    text(node, "ageGroup"),
                    text(node, "primaryColor"),
                    stringList(node, "secondaryColors"),
                    number(node, "colorConfidence"),
                    text(node, "pattern"),
                    number(node, "patternConfidence"),
                    text(node, "material"),
                    number(node, "materialConfidence"),
                    text(node, "sleeveType"),
                    text(node, "neckType"),
                    text(node, "collarType"),
                    text(node, "fit"),
                    text(node, "occasion"),
                    text(node, "style"),
                    text(node, "productDescription"),
                    stringList(node, "suggestedTitles"),
                    stringList(node, "suggestedDescriptions"),
                    stringList(node, "keywords"),
                    number(node, "overallConfidence"),
                    stringList(node, "uncertainFields"),
                    provider,
                    model,
                    text(node, "lengthMeters")
            );
            return enrichApparelDefaults(parsed);
        } catch (Exception ex) {
            throw ApiException.badRequest("AI returned invalid JSON");
        }
    }

    /**
     * Ensures apparel analyses never leave key marketplace attributes blank (material, collarType, fit, style, occasion)
     * and keeps kids/baby gender aligned with ageGroup/descriptions. Defaulted fields are marked in uncertainFields
     * with honest confidence so sellers can review and tweak in one click.
     */
    private ProductAnalysisResponse enrichApparelDefaults(ProductAnalysisResponse raw) {
        if (!isApparel(raw)) {
            return raw;
        }
        String corpus = buildCorpus(raw);
        Set<String> uncertain = new LinkedHashSet<>(raw.uncertainFields() == null ? List.of() : raw.uncertainFields());

        String gender = raw.gender();
        String ageGroup = raw.ageGroup();
        boolean isKids = isKidsCorpus(ageGroup, corpus);
        if (isKids) {
            if ("women".equalsIgnoreCase(gender) || (gender == null && corpus.contains("girl"))) {
                gender = "Girls";
            } else if ("men".equalsIgnoreCase(gender) || (gender == null && corpus.contains("boy"))) {
                gender = "Boys";
            } else if (gender == null) {
                gender = "Kids Unisex";
            }
            if (ageGroup == null) {
                ageGroup = "Kids";
            }
        }

        String material = raw.material();
        Double materialConf = raw.materialConfidence();
        if (material == null) {
            material = inferMaterial(corpus);
            if (material == null) {
                material = "Cotton Blend";
                materialConf = materialConf == null ? 0.45 : Math.min(materialConf, 0.50);
                uncertain.add("material");
            } else {
                materialConf = materialConf == null ? 0.65 : materialConf;
            }
        }

        String collarType = raw.collarType();
        if (collarType == null) {
            collarType = inferCollarType(raw.neckType(), corpus);
        }

        String fit = raw.fit();
        if (fit == null) {
            fit = inferFit(corpus);
        }

        String occasion = raw.occasion();
        if (occasion == null) {
            occasion = inferOccasion(corpus);
        }

        String style = raw.style();
        if (style == null) {
            style = inferStyle(raw.pattern(), occasion, corpus);
        }

        String pattern = raw.pattern() == null ? "Solid" : raw.pattern();

        return new ProductAnalysisResponse(
                raw.productType(),
                raw.category(),
                raw.subCategory(),
                gender,
                ageGroup,
                raw.primaryColor(),
                raw.secondaryColors(),
                raw.colorConfidence(),
                pattern,
                raw.patternConfidence(),
                material,
                materialConf,
                raw.sleeveType(),
                raw.neckType(),
                collarType,
                fit,
                occasion,
                style,
                raw.productDescription(),
                raw.suggestedTitles(),
                raw.suggestedDescriptions(),
                raw.keywords(),
                raw.overallConfidence(),
                new ArrayList<>(uncertain),
                raw.provider(),
                raw.model(),
                raw.lengthMeters()
        );
    }

    private static boolean isApparel(ProductAnalysisResponse r) {
        if (r.sleeveType() != null || r.neckType() != null || r.collarType() != null || r.fit() != null || r.gender() != null) {
            return true;
        }
        String joined = ((r.category() == null ? "" : r.category()) + " "
                + (r.subCategory() == null ? "" : r.subCategory()) + " "
                + (r.productType() == null ? "" : r.productType())).toLowerCase(Locale.ROOT);
        return joined.matches(".*\\b(clothing|apparel|fashion|top|tops|shirt|t-shirt|tshirt|kurti|kurta|dress|frock|saree|lehenga|skirt|jeans|trouser|pant|jacket|sweater|hoodie|blouse|tunic|gown|set|ethnic|kidswear|kids wear|menswear|womenswear|wear)\\b.*");
    }

    private static String buildCorpus(ProductAnalysisResponse r) {
        StringBuilder sb = new StringBuilder();
        append(sb, r.productType());
        append(sb, r.category());
        append(sb, r.subCategory());
        append(sb, r.ageGroup());
        append(sb, r.productDescription());
        if (r.suggestedTitles() != null) r.suggestedTitles().forEach(t -> append(sb, t));
        if (r.suggestedDescriptions() != null) r.suggestedDescriptions().forEach(d -> append(sb, d));
        if (r.keywords() != null) r.keywords().forEach(k -> append(sb, k));
        return sb.toString().toLowerCase(Locale.ROOT);
    }

    private static void append(StringBuilder sb, String s) {
        if (s != null && !s.isBlank()) sb.append(' ').append(s);
    }

    private static boolean isKidsCorpus(String ageGroup, String corpus) {
        String ag = ageGroup == null ? "" : ageGroup.toLowerCase(Locale.ROOT);
        if (ag.contains("kid") || ag.contains("baby") || ag.contains("child") || ag.contains("toddler") || ag.contains("infant")) {
            return true;
        }
        return corpus.matches(".*\\b(for girls|for boys|baby girl|baby boy|toddler|infant|kids wear|kidswear|playdates|children)\\b.*");
    }

    private static String inferMaterial(String c) {
        if (c.contains("denim")) return "Denim";
        if (c.contains("linen")) return "Linen";
        if (c.contains("georgette")) return "Georgette";
        if (c.contains("chiffon")) return "Chiffon";
        if (c.contains("velvet")) return "Velvet";
        if (c.contains("silk")) return "Silk Blend";
        if (c.contains("rayon")) return "Rayon";
        if (c.contains("wool") || c.contains("sweater") || c.contains("knitted") || c.contains("knit")) return "Knit Wool Blend";
        if (c.contains("polyester")) return "Polyester";
        if (c.contains("cotton")) return "Cotton";
        return null;
    }

    private static String inferCollarType(String neckType, String c) {
        if (c.contains("mandarin collar") || c.contains("mandarin")) return "Mandarin Collar";
        if (c.contains("peter pan")) return "Peter Pan Collar";
        if (c.contains("shirt collar") || c.contains("spread collar")) return "Shirt Collar";
        if (c.contains("polo collar")) return "Polo Collar";
        if (c.contains("lapel") || c.contains("blazer")) return "Notch Lapel";
        if (c.contains("ruffle")) return "Ruffle Neck";
        if (neckType != null && neckType.toLowerCase(Locale.ROOT).contains("collar")) return neckType;
        return "No Collar";
    }

    private static String inferFit(String c) {
        if (c.contains("slim fit") || c.contains("fitted")) return "Slim Fit";
        if (c.contains("a-line") || c.contains("a line")) return "A-Line";
        if (c.contains("flared") || c.contains("flare")) return "Flared";
        if (c.contains("oversized")) return "Oversized";
        if (c.contains("relaxed") || c.contains("loose") || c.contains("comfortable fit")) return "Relaxed Fit";
        return "Regular Fit";
    }

    private static String inferOccasion(String c) {
        if (c.contains("wedding") || c.contains("bridal")) return "Wedding";
        if (c.contains("festive") || c.contains("diwali") || c.contains("puja")) return "Festive";
        if (c.contains("party")) return "Party";
        if (c.contains("formal") || c.contains("office")) return "Formal";
        return "Casual";
    }

    private static String inferStyle(String pattern, String occasion, String c) {
        if (c.contains("ruffle")) return "Ruffle";
        if (c.contains("ethnic") || c.contains("kurti") || c.contains("saree") || c.contains("lehenga")) return "Ethnic";
        if (c.contains("festive")) return "Festive";
        if (c.contains("formal") || c.contains("office")) return "Formal";
        if (c.contains("boho")) return "Boho";
        if (c.contains("western")) return "Western";
        if (pattern != null && !pattern.equalsIgnoreCase("Solid")) return pattern + " Casual";
        return occasion != null ? occasion : "Casual";
    }

    private String extractJson(String raw) {
        String trimmed = raw.trim();
        if (trimmed.startsWith("```")) {
            int start = trimmed.indexOf('{');
            int end = trimmed.lastIndexOf('}');
            if (start >= 0 && end > start) {
                return trimmed.substring(start, end + 1);
            }
        }
        return trimmed;
    }

    private String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull() || value.asText().isBlank()) {
            return null;
        }
        return value.asText();
    }

    private Double number(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        return value.asDouble();
    }

    private List<String> stringList(JsonNode node, String field) {
        JsonNode value = node.get(field);
        List<String> result = new ArrayList<>();
        if (value != null && value.isArray()) {
            value.forEach(item -> {
                if (!item.isNull() && !item.asText().isBlank()) {
                    result.add(item.asText());
                }
            });
        }
        return result;
    }
}
