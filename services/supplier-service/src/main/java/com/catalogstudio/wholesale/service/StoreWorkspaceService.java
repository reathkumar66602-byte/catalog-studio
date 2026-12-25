package com.catalogstudio.wholesale.service;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.wholesale.entity.WholesaleStore;
import com.catalogstudio.wholesale.entity.WholesaleStoreMember;
import com.catalogstudio.wholesale.repository.WholesaleStoreMemberRepository;
import com.catalogstudio.wholesale.repository.WholesaleStoreRepository;
import com.catalogstudio.wholesale.security.StorePermission;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Resolves the caller's store workspace via ownership or staff membership,
 * applies lifecycle visibility / read-only rules, and enforces permissions.
 */
@Service
@RequiredArgsConstructor
public class StoreWorkspaceService {

    private final WholesaleAccessService accessService;
    private final WholesaleStoreRepository storeRepository;
    private final WholesaleStoreMemberRepository memberRepository;

    @Transactional(readOnly = true)
    public Optional<StoreWorkspace> findWorkspace(Long userId) {
        if (userId == null) {
            return Optional.empty();
        }
        Optional<WholesaleStore> owned = storeRepository.findByOwnerUserId(userId);
        if (owned.isPresent()) {
            return Optional.of(toWorkspace(owned.get(), WholesaleStoreMember.Role.OWNER, true));
        }
        List<WholesaleStoreMember> memberships = memberRepository.findUsableByUserId(userId);
        for (WholesaleStoreMember membership : memberships) {
            Optional<WholesaleStore> store = storeRepository.findById(membership.getStoreId());
            if (store.isPresent()) {
                return Optional.of(toWorkspace(store.get(), membership.getRole(), false));
            }
        }
        return Optional.empty();
    }

    @Transactional(readOnly = true)
    public StoreWorkspace requireVisible(Long userId, StorePermission permission) {
        accessService.requireSupplierAccess(userId);
        StoreWorkspace workspace = findWorkspace(userId)
                .orElseThrow(() -> ApiException.notFound("Create your store first"));
        if (workspace.hidden()) {
            throw ApiException.forbidden(
                    "This store is closed. Data is retained until the scheduled purge date and is no longer available.");
        }
        requirePermission(workspace, permission);
        return workspace;
    }

    @Transactional(readOnly = true)
    public StoreWorkspace requireVisibleAny(Long userId, StorePermission... permissions) {
        accessService.requireSupplierAccess(userId);
        StoreWorkspace workspace = findWorkspace(userId)
                .orElseThrow(() -> ApiException.notFound("Create your store first"));
        if (workspace.hidden()) {
            throw ApiException.forbidden(
                    "This store is closed. Data is retained until the scheduled purge date and is no longer available.");
        }
        if (permissions != null) {
            for (StorePermission permission : permissions) {
                if (permission != null && workspace.can(permission)) {
                    return workspace;
                }
            }
        }
        throw ApiException.forbidden("You do not have permission for this store action.");
    }

    @Transactional(readOnly = true)
    public StoreWorkspace requireWritable(Long userId, StorePermission permission) {
        StoreWorkspace workspace = requireVisible(userId, permission);
        accessService.requireWritableAccess(userId);
        if (workspace.readOnly()) {
            throw ApiException.forbidden(
                    "This store is scheduled for deletion and is read-only. Revoke deletion within 3 days to continue editing.");
        }
        if (workspace.store().getStatus() != WholesaleStore.Status.ACTIVE) {
            throw ApiException.forbidden("Your store is not active. Complete setup or contact support.");
        }
        return workspace;
    }

    @Transactional(readOnly = true)
    public WholesaleStore requireVisibleStore(Long userId, StorePermission permission) {
        return requireVisible(userId, permission).store();
    }

    @Transactional(readOnly = true)
    public WholesaleStore requireWritableStore(Long userId, StorePermission permission) {
        return requireWritable(userId, permission).store();
    }

    /** Owner creating a brand-new store must hold supplier plan themselves (not a seat). */
    public void requireOwnerSupplierPlan(Long userId) {
        accessService.requireSupplier(userId);
    }

    @Transactional
    public WholesaleStoreMember ensureOwnerMembership(WholesaleStore store) {
        return memberRepository.findByStoreIdAndUserId(store.getId(), store.getOwnerUserId())
                .orElseGet(() -> memberRepository.save(WholesaleStoreMember.builder()
                        .storeId(store.getId())
                        .userId(store.getOwnerUserId())
                        .role(WholesaleStoreMember.Role.OWNER)
                        .status(WholesaleStoreMember.Status.ACTIVE)
                        .invitedBy(store.getOwnerUserId())
                        .activatedAt(Instant.now())
                        .build()));
    }

    private void requirePermission(StoreWorkspace workspace, StorePermission permission) {
        if (permission != null && !workspace.can(permission)) {
            throw ApiException.forbidden("You do not have permission for this store action.");
        }
    }

    private StoreWorkspace toWorkspace(WholesaleStore store, WholesaleStoreMember.Role role, boolean owner) {
        Instant now = Instant.now();
        boolean hidden = store.isHiddenFromWorkspace(now);
        boolean closingVisible = store.isClosingVisible(now);
        boolean readOnly = closingVisible || store.getStatus() == WholesaleStore.Status.CLOSING;
        boolean canRevoke = closingVisible;
        Set<StorePermission> permissions = owner
                ? EnumSet.allOf(StorePermission.class)
                : StorePermission.forRole(role);
        return new StoreWorkspace(store, role, owner, permissions, readOnly && !hidden, hidden, canRevoke);
    }
}
