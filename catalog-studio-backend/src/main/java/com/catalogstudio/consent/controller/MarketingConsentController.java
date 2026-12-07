package com.catalogstudio.consent.controller;

import com.catalogstudio.common.api.ApiResponse;
import com.catalogstudio.consent.entity.MarketingConsent;
import com.catalogstudio.consent.entity.MarketingConsent.Channel;
import com.catalogstudio.consent.entity.MarketingConsent.Status;
import com.catalogstudio.consent.service.MarketingConsentService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/me/marketing-consents")
@RequiredArgsConstructor
@Tag(name = "Marketing Consents")
public class MarketingConsentController {

    private final MarketingConsentService consentService;

    @GetMapping
    public ApiResponse<List<MarketingConsentResponse>> mine() {
        return ApiResponse.ok(consentService.getMine().stream()
                .map(MarketingConsentResponse::from)
                .toList());
    }

    @PutMapping
    public ApiResponse<MarketingConsentResponse> update(
            @Valid @RequestBody MarketingConsentUpdateRequest request
    ) {
        return ApiResponse.ok(
                "Marketing consent updated",
                MarketingConsentResponse.from(
                        consentService.updateMine(request.channel(), request.status())));
    }

    public record MarketingConsentUpdateRequest(
            @NotNull Channel channel,
            @NotNull Status status
    ) {}

    public record MarketingConsentResponse(
            Channel channel,
            Status status,
            String source,
            String legalVersion,
            Instant grantedAt,
            Instant revokedAt,
            Instant updatedAt
    ) {
        static MarketingConsentResponse from(MarketingConsent consent) {
            return new MarketingConsentResponse(
                    consent.getChannel(),
                    consent.getStatus(),
                    consent.getSource(),
                    consent.getLegalVersion(),
                    consent.getGrantedAt(),
                    consent.getRevokedAt(),
                    consent.getUpdatedAt());
        }
    }
}
