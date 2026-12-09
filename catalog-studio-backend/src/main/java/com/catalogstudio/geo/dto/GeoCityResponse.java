package com.catalogstudio.geo.dto;

public record GeoCityResponse(
        Long id,
        String name,
        Long stateId,
        String stateCode,
        String stateName,
        int sortOrder
) {
}
