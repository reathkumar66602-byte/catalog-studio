package com.catalogstudio.email.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.catalogstudio.config.CatalogStudioProperties;
import com.catalogstudio.email.campaigns.ZohoCampaignsSendService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MailDispatchCampaignsTest {

    @Mock CatalogStudioProperties properties;
    @Mock MailIdentityService identityService;
    @Mock ZeptoMailTransport zeptoMailTransport;
    @Mock ZohoSmtpTransport zohoSmtpTransport;
    @Mock ZohoCampaignsSendService zohoCampaignsSendService;
    @InjectMocks MailDispatchService mailDispatchService;

    @Test
    void campaignEmailFailsClosedWhenZohoCampaignsIsMissing() {
        when(properties.mail()).thenReturn(mail(true));
        when(zohoCampaignsSendService.configured()).thenReturn(false);

        String error = mailDispatchService.sendCampaignHtmlOrError(
                "seller@example.com", "Trial ended", "<p>Hi</p>", "Hi");

        assertThat(error).isEqualTo(ZohoCampaignsSendService.NOT_CONFIGURED);
        verify(zohoSmtpTransport, never()).send(org.mockito.ArgumentMatchers.any());
        verify(zeptoMailTransport, never()).send(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void campaignEmailUsesZohoCampaignsWhenConfigured() {
        when(properties.mail()).thenReturn(mail(true));
        when(zohoCampaignsSendService.configured()).thenReturn(true);
        when(zohoCampaignsSendService.sendOne("seller@example.com", null, "Trial ended", "<p>Hi</p>"))
                .thenReturn(null);

        String error = mailDispatchService.sendCampaignHtmlOrError(
                "seller@example.com", "Trial ended", "<p>Hi</p>", "Hi");

        assertThat(error).isNull();
        verify(zohoCampaignsSendService).sendOne("seller@example.com", null, "Trial ended", "<p>Hi</p>");
        verify(zohoSmtpTransport, never()).send(org.mockito.ArgumentMatchers.any());
    }

    private static CatalogStudioProperties.Mail mail(boolean enabled) {
        return new CatalogStudioProperties.Mail(
                enabled, "zoho", "smtppro.zoho.in", 465, "support@catalogstudio.in", "secret",
                "support@catalogstudio.in", "Catalog Studio", true, "https://api.zeptomail.in/v1.1/email", "", "");
    }
}
