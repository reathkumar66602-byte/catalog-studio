package com.catalogstudio.user.controller;

import com.catalogstudio.common.api.ApiResponse;
import com.catalogstudio.common.crypto.DataKek;
import com.catalogstudio.marketplace.entity.MarketplaceConnection;
import com.catalogstudio.marketplace.repository.MarketplaceConnectionRepository;
import com.catalogstudio.security.SecurityUtils;
import com.catalogstudio.user.dto.AccountSecurityStatusResponse;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Non-secret proof a signed-in user can show: passwords are hashed, marketplace secrets are ciphertext. */
@RestController
@RequestMapping("/api/v1/me")
@RequiredArgsConstructor
public class AccountSecurityController {

    private final MarketplaceConnectionRepository connectionRepository;

    @GetMapping("/security")
    public ApiResponse<AccountSecurityStatusResponse> security() {
        Long userId = SecurityUtils.currentUserId();
        List<MarketplaceConnection> connections = connectionRepository.findByUserId(userId);
        int protectedCount = 0;
        for (MarketplaceConnection connection : connections) {
            if (secretsProtected(connection.getConfigurationJson())) {
                protectedCount++;
            }
        }
        String sm = System.getenv("GCP_SECRET_MANAGER_ENABLED");
        boolean smOn = sm != null && ("true".equalsIgnoreCase(sm) || "1".equals(sm));
        return ApiResponse.ok(new AccountSecurityStatusResponse(
                "BCrypt",
                false,
                DataKek.dedicatedKeyConfigured(),
                smOn,
                connections.size(),
                protectedCount,
                "/settings/security"));
    }

    private static boolean secretsProtected(Map<String, Object> json) {
        if (json == null || json.isEmpty()) {
            return true;
        }
        for (String key : List.of(
                "passwordEnc", "clientSecretEnc", "refreshTokenEnc", "secretKeyEnc", "sessionTokenEnc", "sessionCookieEnc")) {
            Object value = json.get(key);
            if (value == null) {
                continue;
            }
            String stored = String.valueOf(value);
            if (!stored.startsWith("enc:v1:") && !stored.startsWith("enc:v2:")) {
                return false;
            }
        }
        return true;
    }
}
