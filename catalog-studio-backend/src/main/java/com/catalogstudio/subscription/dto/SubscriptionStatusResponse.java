package com.catalogstudio.subscription.dto;

import java.util.Map;

public record SubscriptionStatusResponse(
        String plan,
        String status,
        String effectiveStatus,
        String startDate,
        String endDate,
        boolean accessEntitled,
        boolean requiresRecharge,
        /** True when the seller never received trial/paid access (e.g. trialDays=0 signup). */
        boolean awaitingFirstPlan,
        boolean trialActive,
        long daysRemaining,
        Map<String, Object> features,
        String registeredEmail,
        int trialDaysConfigured,
        String rechargeHeadline,
        String rechargeBody,
        String pendingPlan,
        PaymentNotice paymentNotice,
        /**
         * True when the account can still sign in and read/download its own records
         * after the paid/trial window ends. Writes stay locked until recharge.
         */
        boolean accessReadable
) {
    public record PaymentNotice(
            String paymentProvider,
            String whatsappNumber,
            String upiId,
            String payeeName,
            String qrImageUrl,
            String instructions
    ) {}
}
