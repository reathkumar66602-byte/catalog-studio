package com.catalogstudio.wholesale.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record GstMultiStoreAllowRequest(
        @NotBlank @Size(min = 15, max = 15, message = "GSTIN must be 15 characters") String gstin,
        @NotNull @Min(value = 2, message = "Max stores must be at least 2")
        @Max(value = 50, message = "Max stores cannot exceed 50") Integer maxStoreCount,
        @Size(max = 500) String note
) {}
