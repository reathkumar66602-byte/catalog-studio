package com.catalogstudio.interest.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record UserInterestUpdateRequest(
        @NotNull
        @Size(max = 100)
        List<@NotNull UUID> interestUuids
) {}
