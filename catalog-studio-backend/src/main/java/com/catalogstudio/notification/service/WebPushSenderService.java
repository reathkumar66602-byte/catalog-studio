package com.catalogstudio.notification.service;

import com.catalogstudio.notification.entity.UserPushSubscription;
import com.catalogstudio.notification.repository.UserPushSubscriptionRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.nio.charset.StandardCharsets;
import java.security.Security;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import nl.martijndwars.webpush.Notification;
import nl.martijndwars.webpush.PushService;
import org.apache.http.HttpResponse;
import org.apache.http.util.EntityUtils;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.springframework.stereotype.Service;

/**
 * Enterprise asynchronous RFC 8291/8292 Web Push sender.
 * Runs on a dedicated bounded executor so push HTTP latency never slows order/inventory transactions,
 * and automatically deactivates expired 404/410 device subscriptions.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WebPushSenderService {

    private static final int MAX_CONSECUTIVE_FAILURES = 5;

    private final WebPushProperties properties;
    private final UserPushSubscriptionRepository subscriptionRepository;
    private final ObjectMapper objectMapper;

    private volatile PushService pushService;
    private ExecutorService executor;

    @PostConstruct
    void init() {
        executor = new ThreadPoolExecutor(
                2,
                8,
                60L,
                TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(4000),
                r -> {
                    Thread t = new Thread(r, "web-push-worker");
                    t.setDaemon(true);
                    return t;
                },
                new ThreadPoolExecutor.DiscardPolicy());

        if (!properties.isConfigured()) {
            log.info("Web Push VAPID keys not configured; OS push disabled (in-app notifications remain active).");
            return;
        }
        try {
            if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
                Security.addProvider(new BouncyCastleProvider());
            }
            pushService = new PushService(
                    properties.getVapidPublicKey().trim(),
                    properties.getVapidPrivateKey().trim(),
                    properties.getVapidSubject().trim());
            log.info("Web Push sender initialized with VAPID subject {}", properties.getVapidSubject());
        } catch (Exception ex) {
            log.error("Failed to initialize Web Push VAPID keys; OS push disabled: {}", ex.toString());
            pushService = null;
        }
    }

    @PreDestroy
    void shutdown() {
        if (executor != null) {
            executor.shutdownNow();
        }
    }

    public boolean isReady() {
        return pushService != null;
    }

    /** Queues encrypted Web Push delivery to every active device registered for {@code userId}. */
    public void sendToUserAsync(
            Long userId,
            UUID notificationId,
            String category,
            String title,
            String body,
            String deepLink
    ) {
        if (pushService == null || userId == null) {
            return;
        }
        List<UserPushSubscription> subs = subscriptionRepository.findByUserIdAndActiveTrue(userId);
        if (subs.isEmpty()) {
            return;
        }
        byte[] payload = buildPayload(notificationId, category, title, body, deepLink);
        for (UserPushSubscription sub : subs) {
            executor.submit(() -> deliverOne(sub, payload));
        }
    }

    /** Synchronous single-user test send returning how many devices accepted the push. */
    public int sendTestNow(Long userId, String title, String body, String deepLink) {
        if (pushService == null || userId == null) {
            return 0;
        }
        List<UserPushSubscription> subs = subscriptionRepository.findByUserIdAndActiveTrue(userId);
        if (subs.isEmpty()) {
            return 0;
        }
        byte[] payload = buildPayload(UUID.randomUUID(), "TEST", title, body, deepLink);
        int delivered = 0;
        for (UserPushSubscription sub : subs) {
            if (deliverOne(sub, payload)) {
                delivered++;
            }
        }
        return delivered;
    }

    private byte[] buildPayload(UUID notificationId, String category, String title, String body, String deepLink) {
        try {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", notificationId == null ? UUID.randomUUID().toString() : notificationId.toString());
            map.put("category", category == null ? "GENERAL" : category);
            map.put("title", title == null ? "Catalog Studio" : title);
            map.put("body", body == null ? "" : body);
            map.put("deepLink", (deepLink == null || deepLink.isBlank()) ? "/dashboard" : deepLink);
            map.put("tag", category == null ? "catalog-studio" : "cs-" + category.toLowerCase());
            map.put("icon", "/favicon.svg");
            map.put("badge", "/favicon.svg");
            return objectMapper.writeValueAsBytes(map);
        } catch (Exception ex) {
            return "{\"title\":\"Catalog Studio\",\"body\":\"You have a new notification\",\"deepLink\":\"/dashboard\"}"
                    .getBytes(StandardCharsets.UTF_8);
        }
    }

    private boolean deliverOne(UserPushSubscription sub, byte[] payload) {
        PushService svc = this.pushService;
        if (svc == null) {
            return false;
        }
        try {
            Notification notification = new Notification(
                    sub.getEndpoint(),
                    sub.getP256dh(),
                    sub.getAuth(),
                    payload);
            HttpResponse response = svc.send(notification);
            int status = response.getStatusLine().getStatusCode();
            EntityUtils.consumeQuietly(response.getEntity());

            if (status >= 200 && status < 300) {
                if (sub.getFailCount() > 0 || sub.getLastSuccessAt() == null) {
                    sub.setFailCount(0);
                    sub.setLastSuccessAt(Instant.now());
                    subscriptionRepository.save(sub);
                }
                return true;
            }
            if (status == 404 || status == 410) {
                log.info("Deactivating expired push subscription {} (HTTP {})", sub.getUuid(), status);
                sub.setActive(false);
                sub.setFailCount(sub.getFailCount() + 1);
                subscriptionRepository.save(sub);
                return false;
            }
            recordFailure(sub, "HTTP " + status);
            return false;
        } catch (Exception ex) {
            recordFailure(sub, ex.getClass().getSimpleName());
            return false;
        }
    }

    private void recordFailure(UserPushSubscription sub, String reason) {
        try {
            int nextFails = sub.getFailCount() + 1;
            sub.setFailCount(nextFails);
            if (nextFails >= MAX_CONSECUTIVE_FAILURES) {
                sub.setActive(false);
                log.warn("Deactivating push subscription {} after {} consecutive failures ({})",
                        sub.getUuid(), nextFails, reason);
            } else {
                log.debug("Push delivery failure #{} for {}: {}", nextFails, sub.getUuid(), reason);
            }
            subscriptionRepository.save(sub);
        } catch (Exception ignored) {
            // Never propagate background persistence errors.
        }
    }
}
