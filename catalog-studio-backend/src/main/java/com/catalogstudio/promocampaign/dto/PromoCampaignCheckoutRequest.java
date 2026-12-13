package com.catalogstudio.promocampaign.dto;

import jakarta.validation.constraints.Size;

/** Seller-started Cashfree checkout for an approved promotion. */
public record PromoCampaignCheckoutRequest(
        @Size(max = 20) String customerPhone,
        @Size(max = 64) String couponCode
) {}
