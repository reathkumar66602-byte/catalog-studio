package com.catalogstudio.storeseats.dto;

import java.math.BigDecimal;
import java.util.List;

public record SeatPaymentLinkRequest(
        BigDecimal amountInr,
        String mailDescription,
        Integer expiryHours,
        Boolean sendToOwnerEmail,
        Boolean sendToStoreEmail,
        List<String> extraEmails
) {}
