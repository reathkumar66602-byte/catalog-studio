package com.catalogstudio.wholesale.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record PlaceOrderRequest(
        @NotEmpty @Size(max = 100) @Valid List<Item> items,
        @Size(max = 1000) String note,
        /** Required when the buyer's profile has no mobile yet. */
        @Size(max = 20) String mobile,
        @Size(max = 40) String couponCode,
        /** Courier destination. Required on place; ignored on preview. */
        @Size(max = 255) String addressLine1,
        @Size(max = 255) String addressLine2,
        @Size(max = 160) String landmark,
        @Size(max = 120) String city,
        @Size(max = 120) String state,
        @Size(max = 20) String postalCode,
        @Size(max = 80) String country,
        @Size(max = 500) String address
) {
    public record Item(@NotNull UUID variantId, @Min(1) @Max(100000) int quantity) {}
}
