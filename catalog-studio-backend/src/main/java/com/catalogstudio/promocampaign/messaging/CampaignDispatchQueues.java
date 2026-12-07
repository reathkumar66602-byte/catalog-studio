package com.catalogstudio.promocampaign.messaging;

/**
 * RabbitMQ topology names for stage-2 campaign batch workers.
 * Enabled only when {@code catalogstudio.messaging.enabled=true}.
 */
public final class CampaignDispatchQueues {

    public static final String EXCHANGE = "catalogstudio.campaign";
    public static final String WAVE_BATCH_QUEUE = "catalogstudio.campaign.wave.batch";
    public static final String WAVE_BATCH_ROUTING_KEY = "campaign.wave.batch";
    public static final String WAVE_BATCH_DLQ = "catalogstudio.campaign.wave.batch.dlq";
    public static final String WAVE_BATCH_DLQ_ROUTING_KEY = "campaign.wave.batch.dlq";

    private CampaignDispatchQueues() {}
}
