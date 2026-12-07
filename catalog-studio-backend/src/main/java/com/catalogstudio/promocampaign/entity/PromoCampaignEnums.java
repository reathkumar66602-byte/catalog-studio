package com.catalogstudio.promocampaign.entity;

public final class PromoCampaignEnums {

    private PromoCampaignEnums() {}

    /**
     * Seller-funded promo wave type. Keep values stable (DB check constraint).
     * {@code CUSTOM_PROMO} is the catch-all for any free-text offer.
     */
    public enum Kind {
        STORE_FLAT_DISCOUNT,
        NEWLY_LAUNCH_PRODUCT,
        SUPPLIER_PRODUCT,
        NEW_SUPPLIER,
        NEW_COMPANY,
        CATEGORY_ELECTRONICS,
        CATEGORY_GENERAL,
        SEASONAL_OFFER,
        CUSTOM_PROMO,
        SPECIAL_OFFER,
        PRODUCT_PROMOTION,
        STORE_PROMOTION,
        GENERAL_ANNOUNCEMENT,
        FESTIVAL_SEASONAL
    }

    public enum Channel {
        EMAIL,
        WHATSAPP,
        SMS
    }

    public enum AudienceBand {
        B500("500", 500),
        B100("100", 100),
        B1000("1000", 1000),
        B10000("10000", 10000),
        B100000("100000", 100000),
        B1000000("1000000", 1000000),
        CUSTOM("CUSTOM", -1),
        MAX("MAX", Integer.MAX_VALUE);

        private final String code;
        private final int size;

        AudienceBand(String code, int size) {
            this.code = code;
            this.size = size;
        }

        public String code() {
            return code;
        }

        public int size() {
            return size;
        }

        public static AudienceBand fromCode(String raw) {
            String v = raw == null ? "" : raw.trim().toUpperCase();
            for (AudienceBand b : values()) {
                if (b.code.equals(v) || b.name().equals(v)) {
                    return b;
                }
            }
            throw new IllegalArgumentException(
                    "audienceBand must be 100, 500, 1000, 10000, 100000, 1000000, CUSTOM, or MAX");
        }
    }

    public enum IntervalClass {
        SAME_DAY,
        NEXT_DAY,
        PLUS_10_DAYS,
        MONTHLY,
        QUARTERLY,
        HALF_YEARLY,
        YEARLY
    }

    public enum RequestStatus {
        DRAFT,
        PENDING_APPROVAL,
        CHANGES_REQUESTED,
        REJECTED,
        APPROVED_AWAITING_PAYMENT,
        PAYMENT_EXPIRED,
        PAID,
        SCHEDULED,
        RUNNING,
        PAUSED,
        COMPLETED,
        FAILED,
        CANCELLED
    }

    public enum PaymentStatus {
        CREATED,
        SENT,
        PAID,
        EXPIRED,
        FAILED,
        CANCELLED,
        REFUND_PENDING,
        REFUNDED,
        REFUND_FAILED
    }

    public enum ScheduleStatus {
        PENDING,
        RUNNING,
        COMPLETED,
        FAILED,
        CANCELLED
    }
}
