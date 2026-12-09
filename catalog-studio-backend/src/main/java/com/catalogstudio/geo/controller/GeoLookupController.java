package com.catalogstudio.geo.controller;

import com.catalogstudio.common.api.ApiResponse;
import com.catalogstudio.geo.dto.GeoCityResponse;
import com.catalogstudio.geo.dto.GeoStateResponse;
import com.catalogstudio.geo.service.GeoLookupService;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/geo")
@RequiredArgsConstructor
@Tag(name = "Geo")
public class GeoLookupController {

    private final GeoLookupService geoLookupService;

    @GetMapping("/states")
    public ApiResponse<List<GeoStateResponse>> states(
            @RequestParam(required = false, defaultValue = "IN") String country
    ) {
        return ApiResponse.ok(geoLookupService.listStates(country));
    }

    @GetMapping("/cities")
    public ApiResponse<List<GeoCityResponse>> cities(
            @RequestParam(required = false) String stateIds,
            @RequestParam(required = false) String states
    ) {
        return ApiResponse.ok(geoLookupService.listCities(
                GeoLookupService.parseIds(stateIds),
                GeoLookupService.parseNames(states)
        ));
    }
}
