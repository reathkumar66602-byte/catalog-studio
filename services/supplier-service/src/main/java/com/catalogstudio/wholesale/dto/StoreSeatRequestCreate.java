package com.catalogstudio.wholesale.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

public record StoreSeatRequestCreate(
        @Min(1) @Max(50) int extraSeats,
        @Size(max = 1000) String note
) {}
