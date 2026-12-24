package com.catalogstudio.wholesale.service;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.supplier.client.EntitlementClient;
import com.catalogstudio.supplier.client.EntitlementSnapshot;
import com.catalogstudio.wholesale.entity.WholesaleStore;
import com.catalogstudio.wholesale.entity.WholesaleStoreMember;
import com.catalogstudio.wholesale.repository.WholesaleStoreMemberRepository;
import com.catalogstudio.wholesale.repository.WholesaleStoreRepository;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Wholesale capability checks via billing entitlements from platform-api.
 * Store staff seats inherit the store owner's supplier entitlement.
 * After a plan ends, the store owner may still read and download records.
 */
@Service
@RequiredArgsConstructor
public class WholesaleAccessService {

    public static final String SUPPLIER_PLAN = "SUPPLIER";
    public static final String FEATURE_SUPPLIER = "wholesaleSupplier";

    private final EntitlementClient entitlementClient;
    private final WholesaleStoreRepository storeRepository;
    private final WholesaleStoreMemberRepository memberRepository;

    public boolean isLiveStockBuyer(Long userId) {
        return entitlementClient.accessOf(userId).accessEntitled();
    }

    public boolean isSupplier(Long userId) {
        EntitlementSnapshot status = entitlementClient.accessOf(userId);
        if (status.staff()) {
            return true;
        }
        return status.accessEntitled() && hasSupplierCapability(status);
    }

    public void requireLiveStockBuyer(Long userId) {
        if (!isLiveStockBuyer(userId)) {
            throw ApiException.paymentRequired("An active subscription is required to book wholesale stock.");
        }
    }

    /** Buyer order history and GST bill download after the plan ends. */
    public void requireLiveStockBuyerRead(Long userId) {
        EntitlementSnapshot status = entitlementClient.accessOf(userId);
        if (status.staff() || status.canReadRecords()) {
            return;
        }
        throw ApiException.paymentRequired("An active subscription is required to book wholesale stock.");
    }

    /** Owner / plan holder creating or fully managing under their own subscription. */
    public void requireSupplier(Long userId) {
        EntitlementSnapshot status = entitlementClient.accessOf(userId);
        if (status.staff()) {
            return;
        }
        if (!status.accessEntitled()) {
            throw ApiException.paymentRequired("An active subscription is required.");
        }
        if (!hasSupplierCapability(status)) {
            throw ApiException.forbidden("Upgrade to a Supplier plan to open a wholesale store.");
        }
    }

    /**
     * Supplier workspace access: own supplier plan OR active seat on a store whose owner is entitled.
     * Expired owners keep read access to their own store records.
     */
    public void requireSupplierAccess(Long userId) {
        EntitlementSnapshot status = entitlementClient.accessOf(userId);
        if (status.staff()) {
            return;
        }
        if (status.accessEntitled() && hasSupplierCapability(status)) {
            return;
        }
        if (hasSeatUnderEntitledOwner(userId)) {
            return;
        }
        if (status.canReadRecords() && hasSupplierCapability(status) && ownsStore(userId)) {
            return;
        }
        if (!status.accessEntitled()) {
            throw ApiException.paymentRequired("An active subscription is required.");
        }
        throw ApiException.forbidden("Upgrade to a Supplier plan or ask a store owner to invite you.");
    }

    /** Writes stay locked until the owner plan is active again. Staff follow the owner plan. */
    public void requireWritableAccess(Long userId) {
        EntitlementSnapshot status = entitlementClient.accessOf(userId);
        if (status.staff()) {
            return;
        }
        if (status.accessEntitled() && hasSupplierCapability(status)) {
            return;
        }
        if (hasSeatUnderEntitledOwner(userId)) {
            return;
        }
        if (!status.accessEntitled()) {
            throw ApiException.paymentRequired("Recharge the store plan to create bills or change store data.");
        }
        throw ApiException.forbidden("Upgrade to a Supplier plan or ask a store owner to invite you.");
    }

    /** True when the user is a non-owner seat on any usable store membership. */
    public boolean hasStaffSeat(Long userId) {
        if (userId == null || memberRepository == null) {
            return false;
        }
        for (WholesaleStoreMember seat : memberRepository.findUsableByUserId(userId)) {
            Optional<WholesaleStore> store = storeRepository.findById(seat.getStoreId());
            if (store.isPresent() && !userId.equals(store.get().getOwnerUserId())) {
                return true;
            }
        }
        return false;
    }

    public boolean hasSeatUnderEntitledOwner(Long userId) {
        if (userId == null || memberRepository == null) {
            return false;
        }
        List<WholesaleStoreMember> seats = memberRepository.findUsableByUserId(userId);
        for (WholesaleStoreMember seat : seats) {
            Optional<WholesaleStore> store = storeRepository.findById(seat.getStoreId());
            if (store.isEmpty()) {
                continue;
            }
            Long ownerId = store.get().getOwnerUserId();
            if (ownerId.equals(userId)) {
                continue;
            }
            EntitlementSnapshot ownerStatus = entitlementClient.accessOf(ownerId);
            if (ownerStatus.staff() || (ownerStatus.accessEntitled() && hasSupplierCapability(ownerStatus))) {
                return true;
            }
        }
        return false;
    }

    static boolean hasSupplierCapability(EntitlementSnapshot status) {
        String plan = status.plan() == null ? "" : status.plan().toUpperCase(Locale.ROOT);
        if (SUPPLIER_PLAN.equals(plan) || plan.startsWith("SUPPLIER_")) {
            return true;
        }
        Map<String, Object> features = status.features();
        if (features == null) {
            return false;
        }
        Object flag = features.get(FEATURE_SUPPLIER);
        return Boolean.TRUE.equals(flag) || (flag instanceof String text && Boolean.parseBoolean(text));
    }

    private boolean ownsStore(Long userId) {
        return userId != null && storeRepository.findByOwnerUserId(userId).isPresent();
    }
}
