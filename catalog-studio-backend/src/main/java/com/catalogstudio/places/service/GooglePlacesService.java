package com.catalogstudio.places.service;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.config.CatalogStudioProperties;
import com.catalogstudio.places.dto.PlaceSuggestion;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * Resolves Indian address autocomplete and structured details (street/locality, city, state, PIN).
 * Uses Google Places when GOOGLE_MAPS_API_KEY is configured and healthy, and seamlessly falls back
 * to India Post PIN/Post Office lookup + OpenStreetMap Nominatim so address search always works.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GooglePlacesService {

    private static final Pattern PIN_CODE_PATTERN = Pattern.compile("^\\d{6}$");
    private static final String NOMINATIM_USER_AGENT = "CatalogStudio/1.0 (https://www.catalogstudio.in; support@catalogstudio.in)";
    private static final Duration HTTP_TIMEOUT = Duration.ofSeconds(6);
    private static final Duration CACHE_TTL = Duration.ofMinutes(15);
    private static final int MAX_CACHE_SIZE = 1000;

    private final CatalogStudioProperties properties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(4))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private final Map<String, CachedQuery> queryCache = new ConcurrentHashMap<>();
    private final Map<String, CachedDetails> detailsCache = new ConcurrentHashMap<>();

    public List<PlaceSuggestion> autocomplete(String query) {
        if (!StringUtils.hasText(query)) {
            return List.of();
        }
        String trimmed = query.trim();
        if (trimmed.length() < 3) {
            return List.of();
        }

        String cacheKey = trimmed.toLowerCase(Locale.ROOT);
        CachedQuery cached = queryCache.get(cacheKey);
        if (cached != null && !cached.expired()) {
            return cached.suggestions();
        }

        List<PlaceSuggestion> results = List.of();
        String key = properties.google().mapsApiKey();
        if (StringUtils.hasText(key)) {
            results = tryGoogleAutocomplete(trimmed, key.trim());
        }
        if (results.isEmpty()) {
            results = fallbackIndianAutocomplete(trimmed);
        }

        if (!results.isEmpty()) {
            putQueryCache(cacheKey, results);
        }
        return results;
    }

    public PlaceSuggestion.PlaceDetails details(String placeId) {
        if (!StringUtils.hasText(placeId)) {
            throw ApiException.badRequest("Place id is required");
        }
        String id = placeId.trim();

        CachedDetails cached = detailsCache.get(id);
        if (cached != null && !cached.expired()) {
            return cached.details();
        }

        if (id.startsWith("inpost:")) {
            PlaceSuggestion.PlaceDetails resolved = resolveIndiaPostDetails(id);
            if (resolved != null) {
                putDetailsCache(id, resolved);
                return resolved;
            }
            throw ApiException.badRequest("Could not load that postal address");
        }

        if (id.startsWith("osm:")) {
            PlaceSuggestion.PlaceDetails resolved = resolveOsmDetails(id);
            if (resolved != null) {
                putDetailsCache(id, resolved);
                return resolved;
            }
            throw ApiException.badRequest("Could not load that address");
        }

        String key = properties.google().mapsApiKey();
        if (!StringUtils.hasText(key)) {
            throw ApiException.badRequest("Could not load that address");
        }
        try {
            String url = "https://maps.googleapis.com/maps/api/place/details/json?place_id="
                    + URLEncoder.encode(id, StandardCharsets.UTF_8)
                    + "&fields=address_component,formatted_address,geometry,place_id&key="
                    + URLEncoder.encode(key.trim(), StandardCharsets.UTF_8);
            String body = getJson(url, false);
            if (!StringUtils.hasText(body)) {
                throw ApiException.badRequest("Could not load that address");
            }
            JsonNode root = objectMapper.readTree(body);
            String status = root.path("status").asText("");
            if (!"OK".equals(status)) {
                log.warn("Google Places details status={} error={}", status, root.path("error_message").asText(""));
                throw ApiException.badRequest("Could not load that address");
            }
            JsonNode result = root.path("result");
            AddressParts parts = parseGoogleComponents(result.path("address_components"));
            JsonNode location = result.path("geometry").path("location");
            PlaceSuggestion.PlaceDetails details = new PlaceSuggestion.PlaceDetails(
                    result.path("place_id").asText(id),
                    result.path("formatted_address").asText(""),
                    parts.line1,
                    parts.line2,
                    parts.city,
                    parts.state,
                    parts.postalCode,
                    parts.country,
                    decimal(location.path("lat")),
                    decimal(location.path("lng"))
            );
            putDetailsCache(id, details);
            return details;
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn("Google Places details failed: {}", ex.getMessage());
            throw ApiException.badRequest("Could not load that address");
        }
    }

    private List<PlaceSuggestion> tryGoogleAutocomplete(String query, String key) {
        try {
            String url = "https://maps.googleapis.com/maps/api/place/autocomplete/json?input="
                    + URLEncoder.encode(query, StandardCharsets.UTF_8)
                    + "&components=country:in&key=" + URLEncoder.encode(key, StandardCharsets.UTF_8);
            String body = getJson(url, false);
            if (!StringUtils.hasText(body)) {
                return List.of();
            }
            JsonNode root = objectMapper.readTree(body);
            String status = root.path("status").asText("");
            if (!"OK".equals(status)) {
                if (!"ZERO_RESULTS".equals(status)) {
                    log.warn("Google Places autocomplete status={} error={} — falling back to India address lookup",
                            status, root.path("error_message").asText(""));
                }
                return List.of();
            }
            List<PlaceSuggestion> out = new ArrayList<>();
            for (JsonNode prediction : root.path("predictions")) {
                String pid = prediction.path("place_id").asText("");
                String desc = prediction.path("description").asText("");
                if (!pid.isBlank() && !desc.isBlank()) {
                    out.add(new PlaceSuggestion(pid, desc));
                }
            }
            return out;
        } catch (Exception ex) {
            log.warn("Google Places autocomplete failed ({}) — falling back to India address lookup", ex.getMessage());
            return List.of();
        }
    }

    private List<PlaceSuggestion> fallbackIndianAutocomplete(String query) {
        Map<String, PlaceSuggestion> merged = new LinkedHashMap<>();

        if (PIN_CODE_PATTERN.matcher(query).matches()) {
            addIndiaPostSuggestions("https://api.postalpincode.in/pincode/" + query, merged, 8);
            if (merged.size() < 4) {
                addNominatimSuggestions(query + ", India", merged, 4);
            }
            return new ArrayList<>(merged.values());
        }

        // For street/locality/area queries: Nominatim excels at streets, markets, and localities;
        // India Post excels at exact Indian post-office localities with guaranteed 6-digit PIN codes.
        addNominatimSuggestions(query, merged, 6);
        String firstToken = extractLocalityToken(query);
        if (merged.size() < 6 && firstToken.length() >= 3) {
            addIndiaPostSuggestions(
                    "https://api.postalpincode.in/postoffice/" + URLEncoder.encode(firstToken, StandardCharsets.UTF_8),
                    merged,
                    6);
        }

        // Enrich any Nominatim result missing a PIN code when India Post returned a matching city/state PIN.
        enrichMissingPincodes(merged);
        return new ArrayList<>(merged.values());
    }

    private void addIndiaPostSuggestions(String url, Map<String, PlaceSuggestion> merged, int limit) {
        try {
            String body = getJson(url, false);
            if (!StringUtils.hasText(body)) {
                return;
            }
            JsonNode root = objectMapper.readTree(body);
            if (!root.isArray() || root.isEmpty()) {
                return;
            }
            JsonNode first = root.get(0);
            if (!"Success".equalsIgnoreCase(first.path("Status").asText(""))) {
                return;
            }
            JsonNode offices = first.path("PostOffice");
            if (!offices.isArray()) {
                return;
            }
            int added = 0;
            for (JsonNode office : offices) {
                if (added >= limit) {
                    break;
                }
                String name = cleanText(office.path("Name").asText(""));
                String block = cleanText(office.path("Block").asText(""));
                String district = cleanCity(office.path("District").asText(""));
                String state = cleanText(office.path("State").asText(""));
                String pin = cleanPin(office.path("Pincode").asText(""));
                if (name.isBlank() && district.isBlank()) {
                    continue;
                }
                String line1 = name;
                String line2 = !block.isBlank() && !block.equalsIgnoreCase(name) && !block.equalsIgnoreCase(district)
                        && !"NA".equalsIgnoreCase(block) ? block : "";
                String city = !district.isBlank() ? district : block;
                String description = joinUnique(line1, line2, city, state, pin);
                String dedupKey = description.toLowerCase(Locale.ROOT);
                if (merged.containsKey(dedupKey)) {
                    continue;
                }
                String placeId = "inpost:" + pin + ":" + URLEncoder.encode(name, StandardCharsets.UTF_8);
                PlaceSuggestion.PlaceDetails details = new PlaceSuggestion.PlaceDetails(
                        placeId,
                        description,
                        line1,
                        line2,
                        city,
                        state,
                        pin,
                        "India",
                        null,
                        null
                );
                putDetailsCache(placeId, details);
                merged.put(dedupKey, new PlaceSuggestion(placeId, description));
                added++;
            }
        } catch (Exception ex) {
            log.debug("India Post lookup failed for {}: {}", url, ex.getMessage());
        }
    }

    private void addNominatimSuggestions(String query, Map<String, PlaceSuggestion> merged, int limit) {
        try {
            String url = "https://nominatim.openstreetmap.org/search?format=jsonv2&addressdetails=1&countrycodes=in&limit="
                    + limit
                    + "&q=" + URLEncoder.encode(query, StandardCharsets.UTF_8);
            String body = getJson(url, true);
            if (!StringUtils.hasText(body)) {
                return;
            }
            JsonNode results = objectMapper.readTree(body);
            if (!results.isArray()) {
                return;
            }
            for (JsonNode item : results) {
                JsonNode addr = item.path("address");
                String osmType = item.path("osm_type").asText("");
                String osmId = item.path("osm_id").asText("");
                String placeId = (!osmType.isBlank() && !osmId.isBlank())
                        ? "osm:" + osmType.substring(0, 1).toUpperCase(Locale.ROOT) + osmId
                        : "osm:p" + item.path("place_id").asText("");

                PlaceSuggestion.PlaceDetails details = parseNominatimItem(placeId, item, addr);
                if (details.formattedAddress().isBlank()) {
                    continue;
                }
                String dedupKey = details.formattedAddress().toLowerCase(Locale.ROOT);
                if (merged.containsKey(dedupKey)) {
                    continue;
                }
                putDetailsCache(placeId, details);
                merged.put(dedupKey, new PlaceSuggestion(placeId, details.formattedAddress()));
            }
        } catch (Exception ex) {
            log.debug("Nominatim lookup failed for '{}': {}", query, ex.getMessage());
        }
    }

    private PlaceSuggestion.PlaceDetails parseNominatimItem(String placeId, JsonNode item, JsonNode addr) {
        String houseNumber = cleanText(addr.path("house_number").asText(""));
        String road = firstNonBlank(
                addr.path("road").asText(""),
                addr.path("pedestrian").asText(""),
                addr.path("commercial").asText(""),
                addr.path("amenity").asText(""),
                addr.path("building").asText(""));
        String locality = firstNonBlank(
                addr.path("neighbourhood").asText(""),
                addr.path("suburb").asText(""),
                addr.path("quarter").asText(""),
                addr.path("city_district").asText(""),
                addr.path("village").asText(""),
                addr.path("hamlet").asText(""),
                item.path("name").asText(""));
        String city = cleanCity(firstNonBlank(
                addr.path("city").asText(""),
                addr.path("town").asText(""),
                addr.path("state_district").asText(""),
                addr.path("county").asText(""),
                addr.path("municipality").asText("")));
        String state = cleanText(addr.path("state").asText(""));
        String pin = cleanPin(addr.path("postcode").asText(""));

        String street = (houseNumber + " " + road).trim();
        String line1;
        String line2;
        if (!street.isBlank()) {
            line1 = street;
            line2 = (!locality.isBlank() && !locality.equalsIgnoreCase(street) && !locality.equalsIgnoreCase(city))
                    ? locality
                    : "";
        } else {
            line1 = locality;
            line2 = "";
        }
        if (line1.equalsIgnoreCase(city)) {
            line1 = cleanText(item.path("name").asText(""));
        }
        String formatted = joinUnique(line1, line2, city, state, pin);
        if (formatted.isBlank()) {
            formatted = cleanText(item.path("display_name").asText(""));
        }
        return new PlaceSuggestion.PlaceDetails(
                placeId,
                formatted,
                line1,
                line2,
                city,
                state,
                pin,
                cleanText(addr.path("country").asText("India")),
                parseDecimal(item.path("lat").asText("")),
                parseDecimal(item.path("lon").asText(""))
        );
    }

    private void enrichMissingPincodes(Map<String, PlaceSuggestion> merged) {
        Map<String, String> pinByCityState = new LinkedHashMap<>();
        for (PlaceSuggestion suggestion : merged.values()) {
            CachedDetails cached = detailsCache.get(suggestion.placeId());
            if (cached == null) {
                continue;
            }
            PlaceSuggestion.PlaceDetails d = cached.details();
            if (!d.postalCode().isBlank() && !d.city().isBlank()) {
                pinByCityState.putIfAbsent((d.city() + "|" + d.state()).toLowerCase(Locale.ROOT), d.postalCode());
            }
        }
        if (pinByCityState.isEmpty()) {
            return;
        }
        for (PlaceSuggestion suggestion : merged.values()) {
            CachedDetails cached = detailsCache.get(suggestion.placeId());
            if (cached == null || !cached.details().postalCode().isBlank()) {
                continue;
            }
            PlaceSuggestion.PlaceDetails d = cached.details();
            String match = pinByCityState.get((d.city() + "|" + d.state()).toLowerCase(Locale.ROOT));
            if (match != null) {
                putDetailsCache(suggestion.placeId(), new PlaceSuggestion.PlaceDetails(
                        d.placeId(),
                        d.formattedAddress(),
                        d.addressLine1(),
                        d.addressLine2(),
                        d.city(),
                        d.state(),
                        match,
                        d.country(),
                        d.latitude(),
                        d.longitude()
                ));
            }
        }
    }

    private PlaceSuggestion.PlaceDetails resolveIndiaPostDetails(String placeId) {
        String[] parts = placeId.split(":", 3);
        if (parts.length < 2) {
            return null;
        }
        String pin = cleanPin(parts[1]);
        if (pin.isBlank()) {
            return null;
        }
        Map<String, PlaceSuggestion> tmp = new LinkedHashMap<>();
        addIndiaPostSuggestions("https://api.postalpincode.in/pincode/" + pin, tmp, 20);
        CachedDetails exact = detailsCache.get(placeId);
        if (exact != null) {
            return exact.details();
        }
        for (PlaceSuggestion item : tmp.values()) {
            CachedDetails candidate = detailsCache.get(item.placeId());
            if (candidate != null) {
                return candidate.details();
            }
        }
        return null;
    }

    private PlaceSuggestion.PlaceDetails resolveOsmDetails(String placeId) {
        String osmRef = placeId.substring("osm:".length());
        if (osmRef.isBlank() || osmRef.startsWith("p")) {
            return null;
        }
        try {
            String url = "https://nominatim.openstreetmap.org/lookup?format=jsonv2&addressdetails=1&osm_ids="
                    + URLEncoder.encode(osmRef, StandardCharsets.UTF_8);
            String body = getJson(url, true);
            if (!StringUtils.hasText(body)) {
                return null;
            }
            JsonNode arr = objectMapper.readTree(body);
            if (!arr.isArray() || arr.isEmpty()) {
                return null;
            }
            JsonNode item = arr.get(0);
            return parseNominatimItem(placeId, item, item.path("address"));
        } catch (Exception ex) {
            log.debug("Nominatim lookup by id failed for {}: {}", placeId, ex.getMessage());
            return null;
        }
    }

    private String getJson(String url, boolean nominatim) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(HTTP_TIMEOUT)
                .header("Accept", "application/json")
                .GET();
        if (nominatim) {
            builder.header("User-Agent", NOMINATIM_USER_AGENT);
            builder.header("Accept-Language", "en-IN,en;q=0.9");
        }
        HttpResponse<String> response = httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() >= 400) {
            return "";
        }
        return response.body();
    }

    private void putQueryCache(String key, List<PlaceSuggestion> suggestions) {
        if (queryCache.size() >= MAX_CACHE_SIZE) {
            queryCache.clear();
        }
        queryCache.put(key, new CachedQuery(List.copyOf(suggestions), Instant.now().plus(CACHE_TTL)));
    }

    private void putDetailsCache(String key, PlaceSuggestion.PlaceDetails details) {
        if (detailsCache.size() >= MAX_CACHE_SIZE) {
            detailsCache.clear();
        }
        detailsCache.put(key, new CachedDetails(details, Instant.now().plus(CACHE_TTL)));
    }

    private static String extractLocalityToken(String query) {
        String[] segments = query.split(",");
        String raw = segments[0].trim();
        String[] words = raw.split("\\s+");
        if (words.length <= 2) {
            return raw;
        }
        return words[words.length - 1];
    }

    private static String cleanText(String value) {
        return value == null ? "" : value.trim().replaceAll("\\s+", " ");
    }

    private static String cleanCity(String value) {
        String clean = cleanText(value);
        if (clean.endsWith(" District")) {
            clean = clean.substring(0, clean.length() - " District".length()).trim();
        } else if (clean.endsWith(" district")) {
            clean = clean.substring(0, clean.length() - " district".length()).trim();
        }
        return clean;
    }

    private static String cleanPin(String value) {
        if (value == null) {
            return "";
        }
        String digits = value.replaceAll("\\D", "");
        return digits.length() == 6 ? digits : "";
    }

    private static String firstNonBlank(String... values) {
        for (String v : values) {
            String clean = cleanText(v);
            if (!clean.isBlank()) {
                return clean;
            }
        }
        return "";
    }

    private static String joinUnique(String... parts) {
        Set<String> seen = new LinkedHashSet<>();
        List<String> out = new ArrayList<>();
        for (String raw : parts) {
            String clean = cleanText(raw);
            if (clean.isBlank()) {
                continue;
            }
            if (seen.add(clean.toLowerCase(Locale.ROOT))) {
                out.add(clean);
            }
        }
        return String.join(", ", out);
    }

    private static BigDecimal parseDecimal(String raw) {
        if (!StringUtils.hasText(raw)) {
            return null;
        }
        try {
            return new BigDecimal(raw.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static BigDecimal decimal(JsonNode node) {
        if (node == null || node.isMissingNode() || !node.isNumber()) {
            return null;
        }
        return BigDecimal.valueOf(node.asDouble());
    }

    private static AddressParts parseGoogleComponents(JsonNode components) {
        String streetNumber = "";
        String route = "";
        String sublocality = "";
        String city = "";
        String state = "";
        String postal = "";
        String country = "India";
        for (JsonNode component : components) {
            List<String> types = new ArrayList<>();
            component.path("types").forEach(t -> types.add(t.asText()));
            String longName = component.path("long_name").asText("");
            if (types.contains("street_number")) {
                streetNumber = longName;
            } else if (types.contains("route")) {
                route = longName;
            } else if (types.contains("sublocality_level_1") || types.contains("sublocality") || types.contains("neighborhood")) {
                if (sublocality.isBlank()) {
                    sublocality = longName;
                }
            } else if (types.contains("locality") || types.contains("administrative_area_level_2")) {
                if (city.isBlank()) {
                    city = cleanCity(longName);
                }
            } else if (types.contains("administrative_area_level_1")) {
                state = longName;
            } else if (types.contains("postal_code")) {
                postal = cleanPin(longName);
            } else if (types.contains("country")) {
                country = longName;
            }
        }
        String line1 = (streetNumber + " " + route).trim();
        if (line1.isBlank()) {
            line1 = sublocality;
            sublocality = "";
        }
        return new AddressParts(line1, sublocality, city, state, postal, country);
    }

    private record AddressParts(String line1, String line2, String city, String state, String postalCode, String country) {}

    private record CachedQuery(List<PlaceSuggestion> suggestions, Instant expiresAt) {
        boolean expired() {
            return Instant.now().isAfter(expiresAt);
        }
    }

    private record CachedDetails(PlaceSuggestion.PlaceDetails details, Instant expiresAt) {
        boolean expired() {
            return Instant.now().isAfter(expiresAt);
        }
    }
}
