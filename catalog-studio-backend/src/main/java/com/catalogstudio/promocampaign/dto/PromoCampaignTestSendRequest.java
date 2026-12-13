package com.catalogstudio.promocampaign.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

/** Dry-run: send a sample to the signed-in seller only (never to audience). */
public record PromoCampaignTestSendRequest(
        @NotEmpty List<String> channels,
        @NotBlank String description,
        String smsTemplateShape,
        String smsGreeting
) {}
