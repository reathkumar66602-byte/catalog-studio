package com.catalogstudio.geo.service;

import com.catalogstudio.geo.dto.GeoCityResponse;
import com.catalogstudio.geo.dto.GeoStateResponse;
import com.catalogstudio.geo.entity.GeoCity;
import com.catalogstudio.geo.entity.GeoState;
import com.catalogstudio.geo.repository.GeoCityRepository;
import com.catalogstudio.geo.repository.GeoStateRepository;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class GeoLookupService {

    private final GeoStateRepository stateRepository;
    private final GeoCityRepository cityRepository;

    @Transactional(readOnly = true)
    public List<GeoStateResponse> listStates(String countryCode) {
        String country = StringUtils.hasText(countryCode) ? countryCode.trim().toUpperCase(Locale.ROOT) : "IN";
        return stateRepository.findByActiveTrueAndCountryCodeOrderBySortOrderAscNameAsc(country).stream()
                .map(this::toState)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<GeoCityResponse> listCities(Collection<Long> stateIds, Collection<String> stateNames) {
        List<GeoCity> cities;
        if (stateIds != null && !stateIds.isEmpty()) {
            cities = cityRepository.findActiveByStateIds(stateIds);
        } else if (stateNames != null && !stateNames.isEmpty()) {
            List<String> normalized = stateNames.stream()
                    .filter(Objects::nonNull)
                    .map(name -> name.trim().toLowerCase(Locale.ROOT))
                    .filter(StringUtils::hasText)
                    .distinct()
                    .toList();
            cities = normalized.isEmpty()
                    ? cityRepository.findAllActive()
                    : cityRepository.findActiveByStateNames(normalized);
        } else {
            cities = cityRepository.findAllActive();
        }
        return cities.stream().map(this::toCity).toList();
    }

    public static List<Long> parseIds(String csv) {
        if (!StringUtils.hasText(csv)) {
            return List.of();
        }
        return Arrays.stream(csv.split(","))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .map(Long::valueOf)
                .toList();
    }

    public static List<String> parseNames(String csv) {
        if (!StringUtils.hasText(csv)) {
            return List.of();
        }
        return Arrays.stream(csv.split(","))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .toList();
    }

    private GeoStateResponse toState(GeoState state) {
        return new GeoStateResponse(
                state.getId(),
                state.getCode(),
                state.getName(),
                state.getCountryCode(),
                state.getSortOrder()
        );
    }

    private GeoCityResponse toCity(GeoCity city) {
        GeoState state = city.getState();
        return new GeoCityResponse(
                city.getId(),
                city.getName(),
                state.getId(),
                state.getCode(),
                state.getName(),
                city.getSortOrder()
        );
    }
}
