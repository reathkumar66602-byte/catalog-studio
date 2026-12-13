package com.catalogstudio.user.dto;

public record MobileOtpCapabilitiesResponse(
        boolean smsReady,
        boolean whatsappReady,
        String smsNote,
        String whatsappNote,
        String recommendedChannel,
        String templateGuide
) {}
