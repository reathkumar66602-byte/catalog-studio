package com.catalogstudio.campaign.dto;

import java.util.List;

/**
 * Dynamic Meta/Zoho WhatsApp template payload.
 *
 * @param templateName Meta template name or Zoho alias (required for template send)
 * @param language     Meta language code (e.g. {@code en}); ignored by Zoho
 * @param bodyParams   ordered body variables mapped to {{1}}, {{2}}, …
 */
public record WhatsAppTemplateSend(
        String templateName,
        String language,
        List<String> bodyParams
) {
    public static WhatsAppTemplateSend singleBody(String templateName, String language, String body) {
        return new WhatsAppTemplateSend(
                templateName,
                language,
                body == null || body.isBlank() ? List.of() : List.of(body));
    }
}
