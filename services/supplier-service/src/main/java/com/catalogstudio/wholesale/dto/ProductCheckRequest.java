package com.catalogstudio.wholesale.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ProductCheckRequest(
        @NotNull Result result,
        @Size(max = 2000) String note
) {
    public enum Result {
        PASSED,
        FAILED
    }
}
