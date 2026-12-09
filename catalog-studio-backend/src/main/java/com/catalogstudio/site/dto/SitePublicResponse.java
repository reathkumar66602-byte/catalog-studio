package com.catalogstudio.site.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record SitePublicResponse(
        Branding branding,
        Support support,
        EnquiryForm enquiry
) {
    public record Branding(
            String siteName,
            String tagline,
            String heroTitle,
            String heroSubtitle,
            String logoUrl,
            String primaryColor,
            String accentColor,
            String heroBackground,
            String footerText
    ) {}

    public record Support(String email, String phone, String whatsapp) {}

    public record EnquiryForm(boolean enabled, String intro, String successMessage) {}

    public record EnquiryAck(UUID id, String message) {}

    public record SiteSettingsResponse(
            String siteName,
            String tagline,
            String heroTitle,
            String heroSubtitle,
            String logoUrl,
            String primaryColor,
            String accentColor,
            String heroBackground,
            String footerText,
            String supportEmail,
            String mailFromEmail,
            String mailFromName,
            String supportPhone,
            boolean enquiryEnabled,
            String enquiryIntro,
            String enquirySuccessMessage
    ) {}

    public record EnquiryAdminResponse(
            UUID id,
            String name,
            String email,
            String phone,
            String storeName,
            String subject,
            String message,
            String status,
            String replyBody,
            Instant repliedAt,
            Instant createdAt
    ) {}

    public record AdminSiteBundle(
            SiteSettingsResponse settings,
            List<EnquiryAdminResponse> enquiries
    ) {}
}
