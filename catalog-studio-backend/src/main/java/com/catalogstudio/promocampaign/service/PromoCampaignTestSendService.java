package com.catalogstudio.promocampaign.service;

import com.catalogstudio.campaign.service.SmsOutboundService;
import com.catalogstudio.campaign.service.WhatsAppOutboundService;
import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.email.service.MailDispatchService;
import com.catalogstudio.promocampaign.dto.PromoCampaignTestSendRequest;
import com.catalogstudio.promocampaign.dto.PromoCampaignTestSendResponse;
import com.catalogstudio.promocampaign.dto.PromoCampaignTestSendResponse.ChannelResult;
import com.catalogstudio.promocampaign.entity.PromoCampaignEnums.Channel;
import com.catalogstudio.security.SecurityUtils;
import com.catalogstudio.user.entity.User;
import com.catalogstudio.user.repository.UserRepository;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class PromoCampaignTestSendService {

    private final UserRepository userRepository;
    private final MailDispatchService mailDispatchService;
    private final WhatsAppOutboundService whatsAppOutboundService;
    private final SmsOutboundService smsOutboundService;
    private final PromoCampaignChannelStatus channelStatus;

    @Transactional(readOnly = true)
    public PromoCampaignTestSendResponse sendToSelf(PromoCampaignTestSendRequest request) {
        Long userId = SecurityUtils.currentUserId();
        User me = userRepository.findById(userId)
                .orElseThrow(() -> ApiException.unauthorized("Sign in required"));
        List<Channel> channels = PromoCampaignQuoteService.parseChannels(request.channels());
        String body = request.description().trim().replace('\n', ' ');
        if (body.length() < 10) {
            throw ApiException.badRequest("Write at least a short test message (10+ characters)");
        }
        if (body.length() > 500) {
            body = body.substring(0, 500);
        }

        List<ChannelResult> results = new ArrayList<>();
        for (Channel channel : channels) {
            if (!channelStatus.dispatchReady(channel)) {
                results.add(new ChannelResult(channel.name(), false, channelStatus.blockerMessage(channel)));
                continue;
            }
            results.add(switch (channel) {
                case EMAIL -> sendEmail(me, body);
                case WHATSAPP -> sendWhatsApp(me, body);
                case SMS -> sendSms(me, body, request.smsTemplateShape(), request.smsGreeting());
            });
        }
        return new PromoCampaignTestSendResponse(
                "Test messages go only to your login email/mobile — never to your audience.",
                results);
    }

    private ChannelResult sendEmail(User me, String body) {
        if (!StringUtils.hasText(me.getEmail())) {
            return new ChannelResult("EMAIL", false, "Your account has no email");
        }
        String err = mailDispatchService.sendCampaignHtmlOrError(
                me.getEmail(),
                "[TEST] Catalog Studio campaign preview",
                "<p><strong>Test only — not a live campaign.</strong></p><p>"
                        + escape(body) + "</p>",
                "TEST ONLY. " + body);
        return err == null
                ? new ChannelResult("EMAIL", true, "Sent to " + me.getEmail())
                : new ChannelResult("EMAIL", false, err);
    }

    private ChannelResult sendWhatsApp(User me, String body) {
        if (!StringUtils.hasText(me.getMobile())) {
            return new ChannelResult("WHATSAPP", false, "Your account has no mobile number");
        }
        String wa = "TEST: " + body;
        if (wa.length() > 900) {
            wa = wa.substring(0, 900);
        }
        String err = whatsAppOutboundService.sendText(me.getMobile(), wa);
        return err == null
                ? new ChannelResult("WHATSAPP", true, "Sent to your WhatsApp " + me.getMobile())
                : new ChannelResult("WHATSAPP", false, err);
    }

    private ChannelResult sendSms(User me, String body, String shapeRaw, String greetingRaw) {
        if (!StringUtils.hasText(me.getMobile())) {
            return new ChannelResult("SMS", false, "Your account has no mobile number");
        }
        String shape = SmsOutboundService.normalizeShape(shapeRaw);
        SmsOutboundService.SmsPreview preview = smsOutboundService.preview(
                shape,
                StringUtils.hasText(greetingRaw) ? greetingRaw : body);
        if (!preview.compatible()) {
            return new ChannelResult("SMS", false, preview.issues().isEmpty()
                    ? "SMS product name is not DLT-compatible"
                    : preview.issues().get(0));
        }
        String greeting = StringUtils.hasText(greetingRaw) ? greetingRaw.trim() : body;
        String link = SmsOutboundService.SMS_SHAPE_LINK.equals(shape)
                ? SmsOutboundService.SMS_WHITELIST_URL
                : null;
        String err = smsOutboundService.sendPromo(me.getMobile(), greeting, link, null);
        return err == null
                ? new ChannelResult(
                        "SMS",
                        true,
                        "Sent to " + me.getMobile() + " using " + shape + " shell: " + preview.finalSmsBody())
                : new ChannelResult("SMS", false, err);
    }

    private static String escape(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
