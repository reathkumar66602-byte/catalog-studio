package com.catalogstudio.email.campaigns;

public record ZohoCampaignsSendResult(
        String error,
        String listKey,
        String campaignKey
) {
    public boolean ok() {
        return error == null;
    }

    public static ZohoCampaignsSendResult success(String listKey, String campaignKey) {
        return new ZohoCampaignsSendResult(null, listKey, campaignKey);
    }

    public static ZohoCampaignsSendResult failed(String error) {
        return new ZohoCampaignsSendResult(error, null, null);
    }
}
