package com.catalogstudio.wholesale.controller;

import com.catalogstudio.common.api.ApiResponse;
import com.catalogstudio.security.SecurityUtils;
import com.catalogstudio.wholesale.crypto.StoreVaultService;
import com.catalogstudio.wholesale.dto.StoreVaultKeyRequest;
import com.catalogstudio.wholesale.dto.StoreVaultRotateRequest;
import com.catalogstudio.wholesale.dto.StoreVaultSetupResponse;
import com.catalogstudio.wholesale.dto.StoreVaultStatusResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/wholesale/supplier/vault")
@RequiredArgsConstructor
public class StoreVaultController {

    private final StoreVaultService vaultService;

    @GetMapping
    public ApiResponse<StoreVaultStatusResponse> status() {
        return ApiResponse.ok(vaultService.status(SecurityUtils.currentUserId()));
    }

    @PostMapping("/setup")
    public ApiResponse<StoreVaultSetupResponse> setup() {
        return ApiResponse.ok(
                "Save this store bill key now. It is shown only once.",
                vaultService.setup(SecurityUtils.currentUserId()));
    }

    @PostMapping("/confirm")
    public ApiResponse<StoreVaultStatusResponse> confirm(@Valid @RequestBody StoreVaultKeyRequest request) {
        return ApiResponse.ok(
                "Bill totals are now sealed with your store key.",
                vaultService.confirm(SecurityUtils.currentUserId(), request.vaultKey()));
    }

    @PostMapping("/unlock")
    public ApiResponse<StoreVaultStatusResponse> unlock(@Valid @RequestBody StoreVaultKeyRequest request) {
        return ApiResponse.ok(
                "Store bills unlocked.",
                vaultService.unlock(SecurityUtils.currentUserId(), request.vaultKey()));
    }

    @PostMapping("/lock")
    public ApiResponse<StoreVaultStatusResponse> lock() {
        return ApiResponse.ok(
                "Store bills locked. Catalog Studio cannot read the totals until the key is entered again.",
                vaultService.lock(SecurityUtils.currentUserId()));
    }

    @PostMapping("/rotate")
    public ApiResponse<StoreVaultSetupResponse> rotate(@Valid @RequestBody StoreVaultRotateRequest request) {
        return ApiResponse.ok(
                "Bill key rotated. Save the new key now.",
                vaultService.rotate(SecurityUtils.currentUserId(), request.currentKey(), request.newKey()));
    }
}
