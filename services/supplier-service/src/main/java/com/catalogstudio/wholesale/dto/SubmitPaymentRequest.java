package com.catalogstudio.wholesale.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SubmitPaymentRequest(
        @AssertTrue(message = "Confirm you called the supplier before paying")
        boolean calledSupplierConfirmed,
        @NotBlank @Size(max = 1000) String paymentConfirmationNote
) {}
