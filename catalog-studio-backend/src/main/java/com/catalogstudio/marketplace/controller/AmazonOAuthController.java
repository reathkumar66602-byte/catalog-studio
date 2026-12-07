package com.catalogstudio.marketplace.controller;

import com.catalogstudio.common.api.ApiResponse;
import com.catalogstudio.marketplace.dto.AmazonOAuthContinueRequest;
import com.catalogstudio.marketplace.dto.AmazonOAuthContinueResponse;
import com.catalogstudio.marketplace.dto.AmazonOAuthStartResponse;
import com.catalogstudio.marketplace.service.AmazonOAuthService;
import com.catalogstudio.security.SecurityUtils;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/marketplaces/amazon")
@RequiredArgsConstructor
@Tag(name = "Amazon OAuth")
public class AmazonOAuthController {

    private final AmazonOAuthService amazonOAuthService;

    @GetMapping("/oauth/start")
    @PreAuthorize("hasAnyRole('SUPERADMIN', 'ADMIN', 'SELLER')")
    public ApiResponse<AmazonOAuthStartResponse> start() {
        return ApiResponse.ok(amazonOAuthService.start(SecurityUtils.currentUserId()));
    }

    /**
     * After Amazon hits the registered Login URI (frontend), the logged-in seller
     * posts amazon_callback_uri here so we can return the confirm URL with our state.
     */
    @PostMapping("/oauth/continue")
    @PreAuthorize("hasAnyRole('SUPERADMIN', 'ADMIN', 'SELLER')")
    public ApiResponse<AmazonOAuthContinueResponse> continueOAuth(
            @Valid @RequestBody AmazonOAuthContinueRequest request) {
        return ApiResponse.ok(amazonOAuthService.continueFromLoginUri(SecurityUtils.currentUserId(), request));
    }

    /** Amazon redirect URI — public; user binding comes from signed state. */
    @GetMapping("/callback")
    public void callback(
            @RequestParam(value = "state", required = false) String state,
            @RequestParam(value = "selling_partner_id", required = false) String sellingPartnerId,
            @RequestParam(value = "spapi_oauth_code", required = false) String spapiOauthCode,
            HttpServletResponse response) throws IOException {
        response.setHeader("Referrer-Policy", "no-referrer");
        String redirect = amazonOAuthService.handleCallback(state, sellingPartnerId, spapiOauthCode);
        response.sendRedirect(redirect);
    }
}
