package com.catalogstudio.promocampaign.dto;

import java.util.List;

public record PromoSmsPreviewResponse(
        boolean compatible,
        String shape,
        String greetingUsed,
        String finalSmsBody,
        String templateId,
        String whitelistUrl,
        String note,
        List<String> issues
) {}
