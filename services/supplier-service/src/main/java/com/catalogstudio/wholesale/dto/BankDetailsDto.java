package com.catalogstudio.wholesale.dto;

public record BankDetailsDto(
        String accountName,
        String accountNumber,
        String bankName,
        String ifsc,
        String branch,
        boolean masked
) {}
