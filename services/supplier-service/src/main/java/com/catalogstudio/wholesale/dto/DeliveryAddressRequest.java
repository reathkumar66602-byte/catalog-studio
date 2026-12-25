package com.catalogstudio.wholesale.dto;

import jakarta.validation.constraints.Size;

/** Courier destination for a wholesale order. Structured fields are preferred; {@code address} is the composed fallback. */
public record DeliveryAddressRequest(
        @Size(max = 255) String addressLine1,
        @Size(max = 255) String addressLine2,
        @Size(max = 160) String landmark,
        @Size(max = 120) String city,
        @Size(max = 120) String state,
        @Size(max = 20) String postalCode,
        @Size(max = 80) String country,
        @Size(max = 500) String address
) {}
