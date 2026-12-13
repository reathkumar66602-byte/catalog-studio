package com.catalogstudio.promocampaign.dto;

import java.util.List;

public record PromoCampaignTestSendResponse(
        String note,
        List<ChannelResult> results
) {
    public record ChannelResult(String channel, boolean sent, String detail) {}
}
