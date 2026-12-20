package com.catalogstudio.wholesale.dto;

import jakarta.validation.constraints.NotBlank;

/** Confirm store deletion by typing the exact store name. */
public record StoreDeletionRequest(
        @NotBlank String confirmStoreName
) {}
