package com.catalogstudio.wholesale.crypto;

import com.catalogstudio.security.AuthUser;
import com.catalogstudio.security.SecurityUtils;
import com.catalogstudio.wholesale.dto.StoreVaultAuditRow;
import com.catalogstudio.wholesale.entity.StoreVaultAudit;
import com.catalogstudio.wholesale.repository.StoreVaultAuditRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class StoreVaultAuditService {

    private final StoreVaultAuditRepository auditRepository;

    @Transactional
    public void record(Long storeId, String action, String detail) {
        if (storeId == null) {
            return;
        }
        StoreVaultAudit row = new StoreVaultAudit();
        row.setStoreId(storeId);
        SecurityUtils.optionalUser().ifPresent(user -> {
            row.setActorUserId(user.id());
            row.setActorRole(user.role());
        });
        row.setAction(action);
        row.setDetail(trim(detail));
        auditRepository.save(row);
    }

    @Transactional
    public void record(Long storeId, AuthUser actor, String action, String detail) {
        StoreVaultAudit row = new StoreVaultAudit();
        row.setStoreId(storeId);
        if (actor != null) {
            row.setActorUserId(actor.id());
            row.setActorRole(actor.role());
        }
        row.setAction(action);
        row.setDetail(trim(detail));
        auditRepository.save(row);
    }

    @Transactional(readOnly = true)
    public List<StoreVaultAuditRow> recent(Long storeId) {
        return auditRepository.findByStoreIdOrderByCreatedAtDesc(storeId, PageRequest.of(0, 40))
                .stream()
                .map(row -> new StoreVaultAuditRow(
                        row.getAction(),
                        row.getActorUserId(),
                        row.getActorRole(),
                        row.getDetail(),
                        row.getCreatedAt()))
                .toList();
    }

    private static String trim(String detail) {
        if (detail == null) {
            return null;
        }
        return detail.length() <= 240 ? detail : detail.substring(0, 240);
    }
}
