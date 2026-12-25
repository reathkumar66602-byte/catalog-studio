package com.catalogstudio.email.campaigns;

import java.util.Map;

public record ZohoCampaignsRecipient(
        String email,
        String name,
        Map<String, String> fields
) {}
