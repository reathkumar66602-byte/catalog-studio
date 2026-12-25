package com.catalogstudio.wholesale.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.wholesale.dto.PlaceOrderRequest;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DeliveryAddressTest {

    @Test
    void structuredAddressIsComposedAndCourierReady() {
        PlaceOrderRequest request = new PlaceOrderRequest(
                List.of(new PlaceOrderRequest.Item(UUID.randomUUID(), 1)),
                null,
                "9876543210",
                null,
                "Shop 12, Ring Road",
                "Near bus stand",
                "Opp. bank",
                "Surat",
                "Gujarat",
                "395003",
                "India",
                null);
        String address = DeliveryAddress.requireFrom(request);
        assertEquals("Shop 12, Ring Road, Near bus stand, Opp. bank, Surat, Gujarat, 395003, India", address);
        assertTrue(DeliveryAddress.isCourierReady(address));
    }

    @Test
    void missingAddressIsRejected() {
        PlaceOrderRequest request = new PlaceOrderRequest(
                List.of(new PlaceOrderRequest.Item(UUID.randomUUID(), 1)),
                null,
                "9876543210",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null);
        ApiException ex = assertThrows(ApiException.class, () -> DeliveryAddress.requireFrom(request));
        assertTrue(ex.getMessage().toLowerCase().contains("delivery address"));
    }

    @Test
    void pinIsRequired() {
        ApiException ex = assertThrows(
                ApiException.class,
                () -> DeliveryAddress.require("Shop 12 Ring Road", null, null, "Surat", "Gujarat", "3950", "India", null));
        assertTrue(ex.getMessage().toLowerCase().contains("pin"));
        assertFalse(DeliveryAddress.isCourierReady("Shop 12 Ring Road, Surat"));
    }
}
