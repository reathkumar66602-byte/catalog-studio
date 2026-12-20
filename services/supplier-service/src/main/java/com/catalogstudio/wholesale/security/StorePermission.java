package com.catalogstudio.wholesale.security;

import com.catalogstudio.wholesale.entity.WholesaleStoreMember;
import java.util.EnumSet;
import java.util.Set;

/**
 * Fine-grained store workspace permissions. Roles map to a fixed company-standard set.
 */
public enum StorePermission {
    STORE_VIEW,
    STORE_MANAGE,
    STORE_DELETE,
    TEAM_MANAGE,
    PRODUCT_READ,
    PRODUCT_WRITE,
    INVENTORY_WRITE,
    ORDER_READ,
    ORDER_WRITE,
    BILL_READ,
    BILL_WRITE,
    COUPON_MANAGE,
    KHATA_MANAGE;

    public static Set<StorePermission> forRole(WholesaleStoreMember.Role role) {
        return switch (role) {
            case OWNER -> EnumSet.allOf(StorePermission.class);
            case MANAGER -> EnumSet.of(
                    STORE_VIEW, STORE_MANAGE,
                    PRODUCT_READ, PRODUCT_WRITE, INVENTORY_WRITE,
                    ORDER_READ, ORDER_WRITE, BILL_READ, BILL_WRITE,
                    COUPON_MANAGE, KHATA_MANAGE);
            case BILLING -> EnumSet.of(
                    STORE_VIEW, ORDER_READ, ORDER_WRITE, BILL_READ, BILL_WRITE);
            case INVENTORY -> EnumSet.of(
                    STORE_VIEW, PRODUCT_READ, PRODUCT_WRITE, INVENTORY_WRITE, KHATA_MANAGE);
        };
    }
}
