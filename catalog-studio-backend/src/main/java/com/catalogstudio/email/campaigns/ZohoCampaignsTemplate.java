package com.catalogstudio.email.campaigns;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Converts Catalog Studio {{placeholders}} into Zoho Campaigns merge tags
 * for fields that differ per recipient. Shared values are rendered first.
 */
public final class ZohoCampaignsTemplate {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{\\s*([a-zA-Z0-9_]+)\\s*\\}\\}");

    private static final Map<String, String> MERGE_TAGS = Map.of(
            "name", "$[FNAME|there]$",
            "email", "$[EMAIL]$",
            "plan", "$[UD:CSPLAN||]$",
            "endDate", "$[UD:CSENDDATE||]$",
            "daysLeft", "$[UD:CSDAYSLEFT|0|0]$"
    );

    private ZohoCampaignsTemplate() {}

    public static String toMergeHtml(String template, Map<String, String> sharedVars) {
        if (template == null || template.isBlank()) {
            return "";
        }
        Map<String, String> shared = sharedVars == null ? Map.of() : sharedVars;
        Matcher matcher = PLACEHOLDER.matcher(template);
        StringBuilder out = new StringBuilder();
        while (matcher.find()) {
            String key = matcher.group(1);
            String replacement;
            if (MERGE_TAGS.containsKey(key)) {
                replacement = MERGE_TAGS.get(key);
            } else {
                replacement = shared.getOrDefault(key, "");
            }
            matcher.appendReplacement(out, Matcher.quoteReplacement(replacement == null ? "" : replacement));
        }
        matcher.appendTail(out);
        return out.toString();
    }

    public static Map<String, String> contactFields(String email, String name, Map<String, String> vars) {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("Contact Email", email == null ? "" : email.trim().toLowerCase(Locale.ROOT));
        String first = name == null || name.isBlank() ? "there" : name.trim();
        fields.put("First Name", first);
        if (vars != null) {
            putIfPresent(fields, "CSPLAN", vars.get("plan"));
            putIfPresent(fields, "CSENDDATE", vars.get("endDate"));
            putIfPresent(fields, "CSDAYSLEFT", vars.get("daysLeft"));
        }
        return fields;
    }

    private static void putIfPresent(Map<String, String> fields, String key, String value) {
        if (value != null && !value.isBlank()) {
            fields.put(key, value.trim());
        }
    }
}
