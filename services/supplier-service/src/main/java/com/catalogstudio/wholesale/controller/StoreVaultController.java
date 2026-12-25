package com.catalogstudio.wholesale.controller;

import com.catalogstudio.common.api.ApiResponse;
import com.catalogstudio.security.SecurityUtils;
import com.catalogstudio.wholesale.crypto.StoreVaultService;
import com.catalogstudio.wholesale.dto.StoreVaultAuditRow;
import com.catalogstudio.wholesale.dto.StoreVaultBreakGlassIssueRequest;
import com.catalogstudio.wholesale.dto.StoreVaultBreakGlassIssueResponse;
import com.catalogstudio.wholesale.dto.StoreVaultConfirmRequest;
import com.catalogstudio.wholesale.dto.StoreVaultKeyRequest;
import com.catalogstudio.wholesale.dto.StoreVaultRecoverRequest;
import com.catalogstudio.wholesale.dto.StoreVaultRotateRequest;
import com.catalogstudio.wholesale.dto.StoreVaultSetupResponse;
import com.catalogstudio.wholesale.dto.StoreVaultStatusResponse;
import jakarta.validation.Valid;
import java.util.List;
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

    @GetMapping("/audit")
    public ApiResponse<List<StoreVaultAuditRow>> audit() {
        return ApiResponse.ok(vaultService.audit(SecurityUtils.currentUserId()));
    }

    @PostMapping("/setup")
    public ApiResponse<StoreVaultSetupResponse> setup() {
        return ApiResponse.ok(
                "Save this store bill key and the recovery codes now. They are shown only once.",
                vaultService.setup(SecurityUtils.currentUserId()));
    }

    @PostMapping("/confirm")
    public ApiResponse<StoreVaultStatusResponse> confirm(@Valid @RequestBody StoreVaultConfirmRequest request) {
        return ApiResponse.ok(
                "Bill and khata totals are now sealed with your store key.",
                vaultService.confirm(SecurityUtils.currentUserId(), request.vaultKey(), request.savedAcknowledged()));
    }

    @PostMapping("/unlock")
    public ApiResponse<StoreVaultStatusResponse> unlock(@Valid @RequestBody StoreVaultKeyRequest request) {
        return ApiResponse.ok(
                "Store bills unlocked.",
                vaultService.unlock(SecurityUtils.currentUserId(), request.vaultKey()));
    }

    @PostMapping("/recover")
    public ApiResponse<StoreVaultStatusResponse> recover(@Valid @RequestBody StoreVaultRecoverRequest request) {
        return ApiResponse.ok(
                "Recovery code accepted. Rotate the store bill key next.",
                vaultService.recover(SecurityUtils.currentUserId(), request.recoveryCode()));
    }

    @PostMapping("/recovery-codes")
    public ApiResponse<StoreVaultSetupResponse> recoveryCodes(@Valid @RequestBody StoreVaultKeyRequest request) {
        return ApiResponse.ok(
                "Save the new recovery codes now.",
                vaultService.issueRecoveryCodes(SecurityUtils.currentUserId(), request.vaultKey()));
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
                "Bill key rotated. Save the new key and recovery codes now.",
                vaultService.rotate(SecurityUtils.currentUserId(), request.currentKey(), request.newKey()));
    }

    @PostMapping("/break-glass")
    public ApiResponse<StoreVaultBreakGlassIssueResponse> issueBreakGlass(
            @Valid @RequestBody StoreVaultBreakGlassIssueRequest request) {
        return ApiResponse.ok(
                "Support grant created. It is shown only once.",
                vaultService.issueBreakGlass(
                        SecurityUtils.currentUserId(),
                        request.vaultKey(),
                        request.ticketRef(),
                        request.hours()));
    }

    @PostMapping("/break-glass/revoke")
    public ApiResponse<StoreVaultStatusResponse> revokeBreakGlass() {
        return ApiResponse.ok(
                "Support grant revoked. The store is locked.",
                vaultService.revokeBreakGlass(SecurityUtils.currentUserId()));
    }
}
