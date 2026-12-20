package com.catalogstudio.wholesale.service;

import com.catalogstudio.wholesale.entity.WholesaleStore;
import com.catalogstudio.wholesale.entity.WholesaleStoreMember;
import com.catalogstudio.wholesale.security.StorePermission;
import java.util.Set;

/** Resolved supplier workspace for the current user (owner or seat). */
public record StoreWorkspace(
        WholesaleStore store,
        WholesaleStoreMember.Role role,
        boolean owner,
        Set<StorePermission> permissions,
        boolean readOnly,
        boolean hidden,
        boolean canRevokeDeletion
) {
    public boolean can(StorePermission permission) {
        return permissions.contains(permission);
    }
}
