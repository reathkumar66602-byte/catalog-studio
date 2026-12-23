package com.catalogstudio.site;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.email.dto.MailIdentity;
import com.catalogstudio.email.service.MailIdentityService;
import com.catalogstudio.email.service.TemplatedEmailService;
import com.catalogstudio.site.dto.EnquiryRequest;
import com.catalogstudio.site.dto.SitePublicResponse;
import com.catalogstudio.site.dto.SiteSettingsRequest;
import com.catalogstudio.site.entity.Enquiry;
import com.catalogstudio.site.entity.SiteSettings;
import com.catalogstudio.site.repository.EnquiryRepository;
import com.catalogstudio.site.repository.SiteSettingsRepository;
import com.catalogstudio.site.service.SiteService;
import com.catalogstudio.subscription.service.BillingSettingsService;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

@ExtendWith(MockitoExtension.class)
class SiteServiceTest {

    @Mock SiteSettingsRepository settingsRepository;
    @Mock EnquiryRepository enquiryRepository;
    @Mock TemplatedEmailService templatedEmailService;
    @Mock MailIdentityService mailIdentityService;
    @Mock BillingSettingsService billingSettingsService;
    @InjectMocks SiteService siteService;

    private SiteSettings settings;

    @BeforeEach
    void setUp() {
        settings = SiteSettings.builder()
                .siteKey("default")
                .siteName("Catalog Studio")
                .heroTitle("Elevate Your Online Business With Intelligent Image Editing Tools!")
                .supportEmail("support@catalogstudio.local")
                .enquiryEnabled(true)
                .enquirySuccessMessage("Thanks from Catalog Studio")
                .build();
    }

    @Test
    void publicSiteReturnsBrandingSupportAndEnquiry() {
        when(settingsRepository.findBySiteKey("default")).thenReturn(Optional.of(settings));
        when(billingSettingsService.resolvedWhatsappNumber()).thenReturn("919560111849");

        SitePublicResponse site = siteService.getPublicSite();

        assertThat(site.branding().siteName()).isEqualTo("Catalog Studio");
        assertThat(site.support().email()).isEqualTo("support@catalogstudio.local");
        assertThat(site.support().whatsapp()).isEqualTo("919560111849");
        assertThat(site.enquiry().enabled()).isTrue();
    }

    @Test
    void enquiryIsStoredAndEmailedToSupport() {
        when(settingsRepository.findBySiteKey("default")).thenReturn(Optional.of(settings));
        when(mailIdentityService.current()).thenReturn(new MailIdentity(
                "support@catalogstudio.local", "Catalog Studio", "support@catalogstudio.local"));
        when(enquiryRepository.save(any(Enquiry.class))).thenAnswer(inv -> {
            Enquiry enquiry = inv.getArgument(0);
            enquiry.setUuid(UUID.randomUUID());
            return enquiry;
        });

        when(templatedEmailService.send(anyString(), anyString(), anyString(), any())).thenReturn(true);

        var ack = siteService.submitEnquiry(new EnquiryRequest(
                "Asha", "asha@example.com", "9999999999", "Asha Store", "Label crop", "Need help cropping Meesho labels"));

        assertThat(ack.message()).isEqualTo("Thanks from Catalog Studio");
        ArgumentCaptor<Enquiry> captor = ArgumentCaptor.forClass(Enquiry.class);
        verify(enquiryRepository).save(captor.capture());
        assertThat(captor.getValue().getStoreName()).isEqualTo("Asha Store");
        verify(templatedEmailService).send(eq("enquiry-received"), eq("support@catalogstudio.local"), eq("asha@example.com"), any());
        verify(templatedEmailService).send(eq("enquiry-ack"), eq("asha@example.com"), eq("support@catalogstudio.local"), any());
    }

    @Test
    void enquiryRejectedWhenFormDisabled() {
        settings.setEnquiryEnabled(false);
        when(settingsRepository.findBySiteKey("default")).thenReturn(Optional.of(settings));
        assertThatThrownBy(() -> siteService.submitEnquiry(new EnquiryRequest(
                        "Asha", "asha@example.com", null, null, null, "Hello")))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("disabled");
    }

    @Test
    void adminCanUpdateSupportEmailAndBranding() {
        when(settingsRepository.findBySiteKey("default")).thenReturn(Optional.of(settings));
        var updated = siteService.updateSettings(new SiteSettingsRequest(
                "Catalog Studio",
                "New tagline",
                "New hero",
                "Subtitle",
                "/logo.svg",
                "#111111",
                "#22d3ee",
                "#020617",
                "Footer",
                "help@catalogstudio.local",
                "support@catalogstudio.in",
                "Catalog Studio",
                "9000000000",
                true,
                "Ask us",
                "Got it"));
        assertThat(updated.supportEmail()).isEqualTo("help@catalogstudio.local");
        assertThat(updated.mailFromEmail()).isEqualTo("support@catalogstudio.in");
        assertThat(updated.mailFromName()).isEqualTo("Catalog Studio");
        assertThat(updated.primaryColor()).isEqualTo("#111111");
        assertThat(updated.tagline()).isEqualTo("New tagline");
    }

    @Test
    void adminBundleLoadsSettingsAndEnquiries() {
        when(settingsRepository.findBySiteKey("default")).thenReturn(Optional.of(settings));
        var bundle = siteService.adminBundle();
        assertThat(bundle.settings().siteName()).isEqualTo("Catalog Studio");
        assertThat(bundle.enquiries()).isEmpty();
    }

    @Test
    void enquiryInboxDefaultsToNewAndReturnsCounts() {
        Enquiry enquiry = Enquiry.builder()
                .uuid(UUID.randomUUID())
                .name("Asha")
                .email("asha@example.com")
                .message("Need help")
                .status("NEW")
                .createdAt(java.time.Instant.parse("2026-12-24T00:00:00Z"))
                .build();
        when(enquiryRepository.findByStatusOrderByCreatedAtDesc(eq("NEW"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(enquiry)));
        when(enquiryRepository.countGroupedByStatus())
                .thenReturn(List.of(new Object[] {"NEW", 3L}, new Object[] {"REPLIED", 8L}));

        var inbox = siteService.listEnquiries("NEW", "  ", 0, 20);

        assertThat(inbox.content()).hasSize(1);
        assertThat(inbox.content().get(0).email()).isEqualTo("asha@example.com");
        assertThat(inbox.counts().newCount()).isEqualTo(3);
        assertThat(inbox.counts().repliedCount()).isEqualTo(8);
        assertThat(inbox.counts().all()).isEqualTo(11);
        verify(enquiryRepository).findByStatusOrderByCreatedAtDesc(eq("NEW"), any(Pageable.class));
    }
}
