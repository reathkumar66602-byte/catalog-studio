package com.catalogstudio.promocampaign.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PromoCampaignPaymentResponse(
        UUID id,
        String orderId,
        String paymentSessionId,
        BigDecimal amountInr,
        String status,
        Instant expiresAt,
        Instant paidAt,
        String refundId,
        BigDecimal refundAmountInr,
        String refundStatus,
        Instant refundedAt
) {}
