package com.catalogstudio.notification.service;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "catalogstudio.push")
public class WebPushProperties {

    private boolean enabled = true;
    private String vapidPublicKey = "";
    private String vapidPrivateKey = "";
    private String vapidSubject = "mailto:support@catalogstudio.in";
    /** Safety ceiling for a single Live Stock new-product broadcast to protect push throughput. */
    private int broadcastMaxRecipients = 5000;

    public boolean isConfigured() {
        return enabled
                && vapidPublicKey != null && !vapidPublicKey.isBlank()
                && vapidPrivateKey != null && !vapidPrivateKey.isBlank();
    }
}
