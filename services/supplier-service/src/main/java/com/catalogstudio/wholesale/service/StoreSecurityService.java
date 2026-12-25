package com.catalogstudio.wholesale.service;

import com.catalogstudio.common.crypto.DataKek;
import com.catalogstudio.wholesale.crypto.StoreFieldCrypto;
import com.catalogstudio.wholesale.crypto.StoreVaultService;
import com.catalogstudio.wholesale.dto.StoreSecurityStatusResponse;
import com.catalogstudio.wholesale.dto.StoreVaultStatusResponse;
import com.catalogstudio.wholesale.entity.WholesaleStore;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class StoreSecurityService {

    private final StoreWorkspaceService workspaceService;
    private final StoreVaultService vaultService;

    @Transactional(readOnly = true)
    public StoreSecurityStatusResponse status(Long userId) {
        return workspaceService.findWorkspace(userId)
                .map(ws -> of(userId, ws.store()))
                .orElseGet(() -> new StoreSecurityStatusResponse(
                        false, false, false, false, false, null,
                        DataKek.dedicatedKeyConfigured(), false, false, "BCrypt",
                        false, false, 0));
    }

    private StoreSecurityStatusResponse of(Long userId, WholesaleStore store) {
        String pan = store.storedPan();
        String bank = store.storedBankAccountNumber();
        String revealedBank = StringUtils.hasText(bank) ? store.getBankAccountNumber() : null;
        StoreVaultStatusResponse vault = vaultService.status(userId);
        return new StoreSecurityStatusResponse(
                true,
                StringUtils.hasText(pan),
                StoreFieldCrypto.encrypted(pan),
                StringUtils.hasText(bank),
                StoreFieldCrypto.encrypted(bank),
                WholesaleOtpService.maskAccount(revealedBank),
                DataKek.dedicatedKeyConfigured(),
                false,
                vault.sealingEnabled(),
                "BCrypt",
                vault.sealingEnabled(),
                vault.unlocked(),
                vault.sealedBills());
    }
}
