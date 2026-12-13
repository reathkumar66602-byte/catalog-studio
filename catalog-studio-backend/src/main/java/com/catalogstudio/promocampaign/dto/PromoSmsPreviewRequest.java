package com.catalogstudio.promocampaign.dto;

import jakarta.validation.constraints.Size;

public record PromoSmsPreviewRequest(
        @Size(max = 16) String smsTemplateShape,
        @Size(max = 30) String smsGreeting
) {}
