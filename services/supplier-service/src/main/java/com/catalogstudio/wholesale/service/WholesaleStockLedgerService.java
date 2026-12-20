package com.catalogstudio.wholesale.service;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.wholesale.dto.PageResponse;
import com.catalogstudio.wholesale.entity.WholesaleStockMovement;
import com.catalogstudio.wholesale.entity.WholesaleStockMovement.MovementType;
import com.catalogstudio.wholesale.entity.WholesaleStore;
import com.catalogstudio.wholesale.entity.WholesaleVariant;
import com.catalogstudio.wholesale.repository.WholesaleStockMovementRepository;
import com.catalogstudio.wholesale.repository.WholesaleStoreRepository;
import com.catalogstudio.wholesale.repository.WholesaleVariantRepository;
import com.catalogstudio.wholesale.security.StorePermission;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Immutable stock movements audit ledger so suppliers can trace every stock-in, sale,
 * reservation, release, and manual adjustment.
 */
@Service
@RequiredArgsConstructor
public class WholesaleStockLedgerService {

    private final WholesaleStockMovementRepository movementRepository;
    private final WholesaleStoreRepository storeRepository;
    private final WholesaleVariantRepository variantRepository;
    private final WholesaleAccessService accessService;
    private final StoreWorkspaceService workspaceService;

    @Transactional
    public void record(
            Long storeId,
            WholesaleVariant variant,
            MovementType type,
            int qtyDelta,
            String referenceType,
            String referenceId,
            String note,
            Long actorUserId
    ) {
        if (storeId == null || variant == null || variant.getId() == null) {
            return;
        }
        movementRepository.save(WholesaleStockMovement.builder()
                .storeId(storeId)
                .productId(variant.getProductId())
                .variantId(variant.getId())
                .movementType(type)
                .qtyDelta(qtyDelta)
                .onHandAfter(variant.getOnHand())
                .reservedAfter(variant.getReserved())
                .referenceType(referenceType)
                .referenceId(referenceId)
                .note(note)
                .actorUserId(actorUserId)
                .build());
    }

    @Transactional(readOnly = true)
    public PageResponse<StockMovementRow> listMovements(
            Long supplierUserId,
            UUID variantUuid,
            int page,
            int size
    ) {
        WholesaleStore store = workspaceService.requireVisibleStore(supplierUserId, StorePermission.INVENTORY_WRITE);
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        PageRequest pageable = PageRequest.of(safePage, safeSize);

        Page<WholesaleStockMovement> result;
        if (variantUuid != null) {
            WholesaleVariant variant = variantRepository.findByUuid(variantUuid)
                    .orElseThrow(() -> ApiException.notFound("Variant not found"));
            result = movementRepository.findByStoreIdAndVariantIdOrderByCreatedAtDesc(
                    store.getId(), variant.getId(), pageable);
        } else {
            result = movementRepository.findByStoreIdOrderByCreatedAtDesc(store.getId(), pageable);
        }

        List<StockMovementRow> rows = result.getContent().stream()
                .map(m -> new StockMovementRow(
                        m.getUuid(),
                        m.getProductId(),
                        m.getVariantId(),
                        m.getMovementType().name(),
                        m.getQtyDelta(),
                        m.getOnHandAfter(),
                        m.getReservedAfter(),
                        m.getReferenceType(),
                        m.getReferenceId(),
                        m.getNote(),
                        m.getCreatedAt()))
                .toList();
        return PageResponse.of(result, rows);
    }

    public record StockMovementRow(
            UUID id,
            Long productId,
            Long variantId,
            String movementType,
            int qtyDelta,
            int onHandAfter,
            int reservedAfter,
            String referenceType,
            String referenceId,
            String note,
            Instant createdAt
    ) {}
}
