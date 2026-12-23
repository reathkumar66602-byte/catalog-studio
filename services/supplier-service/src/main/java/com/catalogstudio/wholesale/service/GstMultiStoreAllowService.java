package com.catalogstudio.wholesale.service;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.wholesale.dto.GstMultiStoreAllowRequest;
import com.catalogstudio.wholesale.dto.GstMultiStoreAllowResponse;
import com.catalogstudio.wholesale.entity.WholesaleGstinMultiStoreAllow;
import com.catalogstudio.wholesale.repository.WholesaleGstinMultiStoreAllowRepository;
import com.catalogstudio.wholesale.repository.WholesaleStoreRepository;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * Super-admin cap for how many wholesale stores may share one GSTIN.
 * Unlisted GSTINs keep the existing one-store rule.
 */
@Service
@RequiredArgsConstructor
public class GstMultiStoreAllowService {

    public static final int DEFAULT_MAX_STORES = 1;
    public static final int MIN_ALLOWLIST_MAX_STORES = 2;
    public static final int PLATFORM_MAX_STORES = 50;

    private final WholesaleGstinMultiStoreAllowRepository allowRepository;
    private final WholesaleStoreRepository storeRepository;

    @Transactional(readOnly = true)
    public List<GstMultiStoreAllowResponse> list() {
        return allowRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public GstMultiStoreAllowResponse allow(Long adminUserId, GstMultiStoreAllowRequest request) {
        String gstin = requireValidGstin(request.gstin());
        int maxStoreCount = requireMaxStoreCount(request.maxStoreCount());
        WholesaleGstinMultiStoreAllow row = allowRepository.findById(gstin)
                .orElseGet(() -> WholesaleGstinMultiStoreAllow.builder()
                        .gstin(gstin)
                        .createdBy(adminUserId)
                        .build());
        row.setNote(trimToNull(request.note()));
        row.setMaxStoreCount(maxStoreCount);
        row.setUpdatedBy(adminUserId);
        row.setUpdatedAt(Instant.now());
        if (row.getCreatedBy() == null) {
            row.setCreatedBy(adminUserId);
        }
        return toResponse(allowRepository.save(row));
    }

    @Transactional
    public GstMultiStoreAllowResponse update(Long adminUserId, String rawGstin, GstMultiStoreAllowRequest request) {
        String gstin = requireValidGstin(rawGstin);
        WholesaleGstinMultiStoreAllow row = allowRepository.findById(gstin)
                .orElseThrow(() -> ApiException.notFound("This GSTIN is not on the multi-store allowlist"));
        int maxStoreCount = requireMaxStoreCount(request == null ? null : request.maxStoreCount());
        row.setMaxStoreCount(maxStoreCount);
        if (request != null) {
            row.setNote(trimToNull(request.note()));
        }
        row.setUpdatedBy(adminUserId);
        row.setUpdatedAt(Instant.now());
        return toResponse(allowRepository.save(row));
    }

    @Transactional
    public void revoke(String rawGstin) {
        String gstin = requireValidGstin(rawGstin);
        if (!allowRepository.existsById(gstin)) {
            throw ApiException.notFound("This GSTIN is not on the multi-store allowlist");
        }
        allowRepository.deleteById(gstin);
    }

    /**
     * Read-only GST check used by lookup. Keeps the current conflict message for
     * unlisted GSTINs that already have a store.
     */
    @Transactional(readOnly = true)
    public void assertGstinAvailableForLookup(String gstin) {
        assertUnderCap(gstin);
    }

    /**
     * Locks the GSTIN row, then applies the same cap as lookup.
     * Call only inside the store-create transaction.
     */
    @Transactional
    public void assertGstinAvailableForCreate(String gstin) {
        storeRepository.ensureGstinRegistry(gstin);
        storeRepository.lockGstinRegistry(gstin);
        assertUnderCap(gstin);
    }

    static String requireValidGstin(String raw) {
        String gstin = GstVerificationService.normalizeGstin(raw);
        if (!GstVerificationService.isValidFormat(gstin) || !GstVerificationService.hasValidChecksum(gstin)) {
            throw ApiException.badRequest("Enter a valid 15-character GSTIN (for example 27AAPFU0939F1ZV)");
        }
        return gstin;
    }

    private void assertUnderCap(String gstin) {
        long count = storeRepository.countByGstin(gstin);
        if (count <= 0) {
            return;
        }
        int max = maxStoresAllowed(gstin);
        if (count >= max) {
            if (max <= DEFAULT_MAX_STORES) {
                throw ApiException.conflict("A store is already registered with this GSTIN");
            }
            throw ApiException.conflict("This GSTIN already has the maximum of " + max + " stores allowed");
        }
    }

    private int maxStoresAllowed(String gstin) {
        return allowRepository.findById(gstin)
                .map(row -> Math.max(row.getMaxStoreCount(), MIN_ALLOWLIST_MAX_STORES))
                .orElse(DEFAULT_MAX_STORES);
    }

    private static int requireMaxStoreCount(Integer maxStoreCount) {
        if (maxStoreCount == null || maxStoreCount < MIN_ALLOWLIST_MAX_STORES || maxStoreCount > PLATFORM_MAX_STORES) {
            throw ApiException.badRequest("Max stores must be between 2 and 50");
        }
        return maxStoreCount;
    }

    private GstMultiStoreAllowResponse toResponse(WholesaleGstinMultiStoreAllow row) {
        return new GstMultiStoreAllowResponse(
                row.getGstin(),
                row.getNote(),
                row.getMaxStoreCount(),
                storeRepository.countByGstin(row.getGstin()),
                row.getCreatedBy(),
                row.getCreatedAt(),
                row.getUpdatedBy(),
                row.getUpdatedAt());
    }

    private static String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
