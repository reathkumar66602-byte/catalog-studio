package com.catalogstudio.wholesale.service;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.wholesale.dto.DeliveryAddressRequest;
import com.catalogstudio.wholesale.dto.PlaceOrderRequest;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.util.StringUtils;

/** Validates and snapshots a courier-ready Indian delivery address onto the order. */
public final class DeliveryAddress {

    private static final Pattern PIN = Pattern.compile("^[1-9][0-9]{5}$");
    private static final Pattern PIN_IN_TEXT = Pattern.compile("\\b[1-9][0-9]{5}\\b");
    private static final int MIN_COMPOSED = 12;
    private static final int MAX_COMPOSED = 500;

    private DeliveryAddress() {}

    public static String requireFrom(PlaceOrderRequest request) {
        return require(
                request.addressLine1(),
                request.addressLine2(),
                request.landmark(),
                request.city(),
                request.state(),
                request.postalCode(),
                request.country(),
                request.address());
    }

    public static String requireFrom(DeliveryAddressRequest request) {
        if (request == null) {
            throw missing();
        }
        return require(
                request.addressLine1(),
                request.addressLine2(),
                request.landmark(),
                request.city(),
                request.state(),
                request.postalCode(),
                request.country(),
                request.address());
    }

    public static boolean isCourierReady(String address) {
        if (!StringUtils.hasText(address)) {
            return false;
        }
        String value = address.trim();
        return value.length() >= MIN_COMPOSED && PIN_IN_TEXT.matcher(value).find();
    }

    public static void requireCourierReady(String address) {
        if (!isCourierReady(address)) {
            throw ApiException.badRequest(
                    "Add a delivery address with street, city, state, and 6-digit PIN before courier dispatch.");
        }
    }

    static String require(
            String addressLine1,
            String addressLine2,
            String landmark,
            String city,
            String state,
            String postalCode,
            String country,
            String composedFallback) {
        String line1 = trim(addressLine1);
        String line2 = trim(addressLine2);
        String mark = trim(landmark);
        String cityValue = trim(city);
        String stateValue = trim(state);
        String pin = trim(postalCode);
        String countryValue = trim(country);
        boolean structured = StringUtils.hasText(line1)
                || StringUtils.hasText(cityValue)
                || StringUtils.hasText(stateValue)
                || StringUtils.hasText(pin);

        if (structured) {
            if (!StringUtils.hasText(line1) || line1.length() < 5) {
                throw ApiException.badRequest("Enter the street / shop address for courier delivery.");
            }
            if (!StringUtils.hasText(cityValue)) {
                throw ApiException.badRequest("Enter the delivery city.");
            }
            if (!StringUtils.hasText(stateValue)) {
                throw ApiException.badRequest("Enter the delivery state.");
            }
            if (!StringUtils.hasText(pin) || !PIN.matcher(pin).matches()) {
                throw ApiException.badRequest("Enter a valid 6-digit delivery PIN code.");
            }
            if (!StringUtils.hasText(countryValue)) {
                countryValue = "India";
            }
            return compose(line1, line2, mark, cityValue, stateValue, pin, countryValue);
        }

        String fallback = trim(composedFallback);
        if (!StringUtils.hasText(fallback) || fallback.length() < MIN_COMPOSED) {
            throw missing();
        }
        if (!PIN_IN_TEXT.matcher(fallback).find()) {
            throw ApiException.badRequest("Delivery address must include a 6-digit PIN code.");
        }
        if (fallback.length() > MAX_COMPOSED) {
            throw ApiException.badRequest("Delivery address is too long.");
        }
        return fallback;
    }

    private static String compose(String... parts) {
        List<String> values = new ArrayList<>();
        for (String part : parts) {
            if (StringUtils.hasText(part)) {
                values.add(part.trim());
            }
        }
        String composed = String.join(", ", values);
        if (composed.length() > MAX_COMPOSED) {
            throw ApiException.badRequest("Delivery address is too long.");
        }
        return composed;
    }

    private static ApiException missing() {
        return ApiException.badRequest(
                "Delivery address is required before placing an order. Add street, city, state, and 6-digit PIN so the store can courier the goods.");
    }

    private static String trim(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.trim().replaceAll("\\s+", " ");
    }
}
