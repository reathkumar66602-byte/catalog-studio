package com.catalogstudio.wholesale.controller;

import com.catalogstudio.common.api.ApiResponse;
import com.catalogstudio.common.exception.ApiException;
import com.catalogstudio.supplier.config.SupplierProperties;
import com.catalogstudio.wholesale.repository.WholesaleStoreRepository;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/v1/stores")
@RequiredArgsConstructor
public class WholesaleInternalStoreController {

    private final SupplierProperties properties;
    private final WholesaleStoreRepository storeRepository;

    @GetMapping("/owner-ids")
    public ApiResponse<List<Long>> ownerIds(HttpServletRequest request) {
        requireInternalKey(request);
        return ApiResponse.ok(storeRepository.findOwnerUserIds());
    }

    private void requireInternalKey(HttpServletRequest request) {
        String expected = properties.platform().internalApiKey();
        String provided = request.getHeader("X-Internal-Api-Key");
        if (!StringUtils.hasText(expected) || !StringUtils.hasText(provided)
                || !MessageDigest.isEqual(
                        expected.getBytes(StandardCharsets.UTF_8),
                        provided.getBytes(StandardCharsets.UTF_8))) {
            throw ApiException.unauthorized("Invalid internal API key");
        }
    }
}
