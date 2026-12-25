package com.catalogstudio.promocampaign.service;

import com.catalogstudio.campaign.service.SmsOutboundService;
import com.catalogstudio.campaign.service.WhatsAppOutboundService;
import com.catalogstudio.config.CatalogStudioProperties;
import com.catalogstudio.email.campaigns.ZohoCampaignsSendService;
import com.catalogstudio.promocampaign.dto.PromoCampaignQuoteResponse.ChannelCapability;
import com.catalogstudio.promocampaign.entity.PromoCampaignEnums.Channel;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Live channel readiness from mail / WhatsApp / SMS provider config (not hardcoded blockers).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PromoCampaignChannelStatus {

    private final CatalogStudioProperties properties;
    private final WhatsAppOutboundService whatsAppOutboundService;
    private final SmsOutboundService smsOutboundService;
    private final ZohoCampaignsSendService zohoCampaignsSendService;

    public List<ChannelCapability> capabilities() {
        List<ChannelCapability> list = new ArrayList<>();
        list.add(emailCapability());
        list.add(whatsAppCapability());
        list.add(smsCapability());
        return list;
    }

    public boolean dispatchReady(Channel channel) {
        return switch (channel) {
            case EMAIL -> emailReady();
            case WHATSAPP -> whatsAppOutboundService.configured();
            case SMS -> smsOutboundService.configured();
        };
    }

    public String blockerMessage(Channel channel) {
        if (dispatchReady(channel)) {
            return null;
        }
        return switch (channel) {
            case EMAIL -> "Email is not available right now. Please choose another channel or try again later.";
            case WHATSAPP -> "WhatsApp is not available yet. Please use Email for now, or contact Catalog Studio support.";
            case SMS -> "SMS is not available yet. Please use Email for now, or contact Catalog Studio support.";
        };
    }

    private ChannelCapability emailCapability() {
        if (emailReady()) {
            return new ChannelCapability(
                    Channel.EMAIL.name(),
                    "READY",
                    "Ready to send promotional emails through Zoho Campaigns.");
        }
        return new ChannelCapability(
                Channel.EMAIL.name(),
                "BLOCKED",
                "Email delivery is temporarily unavailable. Contact support if this continues.");
    }

    private ChannelCapability whatsAppCapability() {
        if (whatsAppOutboundService.configured()) {
            return new ChannelCapability(
                    Channel.WHATSAPP.name(),
                    "READY",
                    "Ready to send WhatsApp messages to consented customers.");
        }
        // Log ops detail; never expose tokens / env keys / WABA ids to sellers.
        log.debug("WhatsApp blocked: {}", whatsAppOutboundService.capabilityMessage());
        return new ChannelCapability(
                Channel.WHATSAPP.name(),
                "BLOCKED",
                "WhatsApp is being set up. You can still create campaigns with Email.");
    }

    private ChannelCapability smsCapability() {
        if (smsOutboundService.configured()) {
            return new ChannelCapability(
                    Channel.SMS.name(),
                    "READY",
                    "Ready to send SMS to consented customers.");
        }
        log.debug("SMS blocked: {}", smsOutboundService.capabilityMessage());
        return new ChannelCapability(
                Channel.SMS.name(),
                "BLOCKED",
                "SMS is being set up. You can still create campaigns with Email.");
    }

    private boolean emailReady() {
        CatalogStudioProperties.Mail mail = properties.mail();
        return mail != null && mail.enabled() && zohoCampaignsSendService.configured();
    }
}
