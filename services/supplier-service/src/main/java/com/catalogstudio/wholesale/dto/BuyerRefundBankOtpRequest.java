package com.catalogstudio.wholesale.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record BuyerRefundBankOtpRequest(
        @NotBlank @Size(max = 160) String bankAccountName,
        @NotBlank @Size(max = 40) String bankAccountNumber,
        @NotBlank @Size(max = 120) String bankName,
        @NotBlank @Pattern(regexp = "^[A-Z]{4}0[A-Z0-9]{6}$", message = "Enter a valid IFSC") String bankIfsc,
        @Size(max = 120) String bankBranch
) {}
