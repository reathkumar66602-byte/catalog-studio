package com.catalogstudio.geo.dto;

public record GeoStateResponse(
        Long id,
        String code,
        String name,
        String countryCode,
        int sortOrder
) {
}
