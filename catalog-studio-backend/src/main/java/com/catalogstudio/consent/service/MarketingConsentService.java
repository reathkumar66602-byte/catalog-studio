package com.catalogstudio.consent.service;

import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.consent.entity.MarketingConsent;
import com.catalogstudio.consent.entity.MarketingConsent.Channel;
import com.catalogstudio.consent.entity.MarketingConsent.Status;
import com.catalogstudio.consent.repository.MarketingConsentRepository;
import com.catalogstudio.security.SecurityUtils;
import com.catalogstudio.user.entity.User;
import com.catalogstudio.user.repository.UserRepository;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MarketingConsentService {

    private final MarketingConsentRepository consentRepository;
    private final UserRepository userRepository;

    @Transactional
    public List<MarketingConsent> getMine() {
        Long userId = SecurityUtils.currentUserId();
        ensureDefaultOptIn(userId);
        return consentRepository.findByUser_IdOrderByChannelAsc(userId);
    }

    @Transactional
    public MarketingConsent updateMine(Channel channel, Status status) {
        Long userId = SecurityUtils.currentUserId();
        ensureDefaultOptIn(userId);
        MarketingConsent consent = consentRepository.findByUser_IdAndChannel(userId, channel)
                .orElseThrow(() -> ApiException.notFound("Marketing consent not found"));
        Instant now = Instant.now();
        consent.setStatus(status);
        consent.setSource("USER");
        if (status == Status.OPTED_IN) {
            consent.setGrantedAt(now);
            consent.setRevokedAt(null);
        } else if (status == Status.OPTED_OUT) {
            consent.setGrantedAt(null);
            consent.setRevokedAt(now);
        } else {
            consent.setGrantedAt(null);
            consent.setRevokedAt(null);
        }
        return consentRepository.save(consent);
    }

    @Transactional(readOnly = true)
    public boolean isOptedIn(Long userId, Channel channel) {
        return consentRepository.existsByUser_IdAndChannelAndStatus(userId, channel, Status.OPTED_IN);
    }

    @Transactional
    public void ensureDefaultOptIn(Long userId) {
        List<MarketingConsent> existing = consentRepository.findByUser_IdOrderByChannelAsc(userId);
        Set<Channel> existingChannels = existing.stream()
                .map(MarketingConsent::getChannel)
                .collect(Collectors.toSet());
        List<Channel> missing = Arrays.stream(Channel.values())
                .filter(channel -> !existingChannels.contains(channel))
                .toList();
        if (missing.isEmpty()) {
            return;
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("User not found"));
        Instant now = Instant.now();
        consentRepository.saveAll(missing.stream()
                .map(channel -> MarketingConsent.builder()
                        .user(user)
                        .channel(channel)
                        .status(Status.OPTED_IN)
                        .source("SYSTEM_DEFAULT")
                        .grantedAt(now)
                        .build())
                .toList());
    }
}
