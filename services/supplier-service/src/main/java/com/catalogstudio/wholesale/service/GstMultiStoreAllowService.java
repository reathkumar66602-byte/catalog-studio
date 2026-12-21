package com.catalogstudio.wholesale.service;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.wholesale.dto.GstMultiStoreAllowRequest;
import com.catalogstudio.wholesale.dto.GstMultiStoreAllowResponse;
import com.catalogstudio.wholesale.entity.WholesaleGstinMultiStoreAllow;
import com.catalogstudio.wholesale.repository.WholesaleGstinMultiStoreAllowRepository;
import com.catalogstudio.wholesale.repository.WholesaleStoreRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * Super-admin allowlist for opening more than one wholesale store on the same GSTIN.
 * Unlisted GSTINs keep the existing one-store rule.
 */
@Service
@RequiredArgsConstructor
public class GstMultiStoreAllowService {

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
        WholesaleGstinMultiStoreAllow row = allowRepository.findById(gstin)
                .orElseGet(() -> WholesaleGstinMultiStoreAllow.builder()
                        .gstin(gstin)
                        .createdBy(adminUserId)
                        .build());
        row.setNote(trimToNull(request.note()));
        if (row.getCreatedBy() == null) {
            row.setCreatedBy(adminUserId);
        }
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

    private boolean isAllowed(String gstin) {
        return gstin != null && allowRepository.existsById(gstin);
    }

    /**
     * Read-only GST check used by lookup. Keeps the current conflict message for
     * unlisted GSTINs that already have a store.
     */
    @Transactional(readOnly = true)
    public void assertGstinAvailableForLookup(String gstin) {
        if (storeRepository.countByGstin(gstin) > 0 && !isAllowed(gstin)) {
            throw ApiException.conflict("A store is already registered with this GSTIN");
        }
    }

    /**
     * Locks the GSTIN row, then applies the same uniqueness rule as lookup.
     * Call only inside the store-create transaction.
     */
    @Transactional
    public void assertGstinAvailableForCreate(String gstin) {
        storeRepository.ensureGstinRegistry(gstin);
        storeRepository.lockGstinRegistry(gstin);
        if (storeRepository.countByGstin(gstin) > 0 && !isAllowed(gstin)) {
            throw ApiException.conflict("A store is already registered with this GSTIN");
        }
    }

    static String requireValidGstin(String raw) {
        String gstin = GstVerificationService.normalizeGstin(raw);
        if (!GstVerificationService.isValidFormat(gstin) || !GstVerificationService.hasValidChecksum(gstin)) {
            throw ApiException.badRequest("Enter a valid 15-character GSTIN (for example 27AAPFU0939F1ZV)");
        }
        return gstin;
    }

    private GstMultiStoreAllowResponse toResponse(WholesaleGstinMultiStoreAllow row) {
        return new GstMultiStoreAllowResponse(
                row.getGstin(),
                row.getNote(),
                storeRepository.countByGstin(row.getGstin()),
                row.getCreatedBy(),
                row.getCreatedAt());
    }

    private static String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
