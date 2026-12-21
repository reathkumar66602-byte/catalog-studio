package com.catalogstudio.wholesale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.wholesale.dto.GstMultiStoreAllowRequest;
import com.catalogstudio.wholesale.entity.WholesaleGstinMultiStoreAllow;
import com.catalogstudio.wholesale.repository.WholesaleGstinMultiStoreAllowRepository;
import com.catalogstudio.wholesale.repository.WholesaleStoreRepository;
import com.catalogstudio.wholesale.service.GstMultiStoreAllowService;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class GstMultiStoreAllowServiceTest {

    private static final String GSTIN = "27AAPFU0939F1ZV";

    private WholesaleGstinMultiStoreAllowRepository allowRepository;
    private WholesaleStoreRepository storeRepository;
    private GstMultiStoreAllowService service;

    @BeforeEach
    void setUp() {
        allowRepository = mock(WholesaleGstinMultiStoreAllowRepository.class);
        storeRepository = mock(WholesaleStoreRepository.class);
        service = new GstMultiStoreAllowService(allowRepository, storeRepository);
    }

    @Test
    void unlistedGstinStillConflictsWhenAStoreExists() {
        when(storeRepository.countByGstin(GSTIN)).thenReturn(1L);
        when(allowRepository.existsById(GSTIN)).thenReturn(false);

        assertThatThrownBy(() -> service.assertGstinAvailableForLookup(GSTIN))
                .isInstanceOf(ApiException.class)
                .hasMessage("A store is already registered with this GSTIN");
    }

    @Test
    void allowlistedGstinCanBeLookedUpWhenAStoreAlreadyExists() {
        when(storeRepository.countByGstin(GSTIN)).thenReturn(1L);
        when(allowRepository.existsById(GSTIN)).thenReturn(true);

        service.assertGstinAvailableForLookup(GSTIN);
    }

    @Test
    void unusedGstinStaysAvailableWithoutAllowlist() {
        when(storeRepository.countByGstin(GSTIN)).thenReturn(0L);

        service.assertGstinAvailableForLookup(GSTIN);
        verify(allowRepository, never()).existsById(anyString());
    }

    @Test
    void createLocksRegistryThenKeepsDefaultUniqueness() {
        when(storeRepository.lockGstinRegistry(GSTIN)).thenReturn(GSTIN);
        when(storeRepository.countByGstin(GSTIN)).thenReturn(1L);
        when(allowRepository.existsById(GSTIN)).thenReturn(false);

        assertThatThrownBy(() -> service.assertGstinAvailableForCreate(GSTIN))
                .isInstanceOf(ApiException.class)
                .hasMessage("A store is already registered with this GSTIN");
        verify(storeRepository).ensureGstinRegistry(GSTIN);
        verify(storeRepository).lockGstinRegistry(GSTIN);
    }

    @Test
    void allowRejectsInvalidGstin() {
        assertThatThrownBy(() -> service.allow(1L, new GstMultiStoreAllowRequest("INVALIDGSTIN12", "note")))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("valid 15-character GSTIN");
    }

    @Test
    void allowSavesNormalizedGstin() {
        when(allowRepository.findById(GSTIN)).thenReturn(Optional.empty());
        when(allowRepository.save(org.mockito.ArgumentMatchers.any(WholesaleGstinMultiStoreAllow.class)))
                .thenAnswer(invocation -> {
                    WholesaleGstinMultiStoreAllow row = invocation.getArgument(0);
                    row.setCreatedAt(Instant.parse("2026-12-22T00:00:00Z"));
                    return row;
                });
        when(storeRepository.countByGstin(GSTIN)).thenReturn(1L);

        var saved = service.allow(9L, new GstMultiStoreAllowRequest(" 27aapfu0939f1zv ", " second branch "));

        assertThat(saved.gstin()).isEqualTo(GSTIN);
        assertThat(saved.note()).isEqualTo("second branch");
        assertThat(saved.storeCount()).isEqualTo(1L);
        assertThat(saved.createdBy()).isEqualTo(9L);
    }
}
