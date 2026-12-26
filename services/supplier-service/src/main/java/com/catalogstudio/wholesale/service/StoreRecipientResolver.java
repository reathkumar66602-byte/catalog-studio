package com.catalogstudio.wholesale.service;

import com.catalogstudio.wholesale.entity.WholesaleStore;
import com.catalogstudio.wholesale.entity.WholesaleStoreMember;
import com.catalogstudio.wholesale.repository.WholesaleStoreMemberRepository;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Resolves all active user IDs (owner + active team seats) who should receive store alerts. */
@Component
@RequiredArgsConstructor
public class StoreRecipientResolver {

    private final WholesaleStoreMemberRepository memberRepository;

    public List<Long> resolveForStore(WholesaleStore store) {
        if (store == null) {
            return List.of();
        }
        Set<Long> recipients = new LinkedHashSet<>();
        if (store.getOwnerUserId() != null) {
            recipients.add(store.getOwnerUserId());
        }
        if (store.getId() != null) {
            for (WholesaleStoreMember member : memberRepository.findByStoreIdOrderByCreatedAtAsc(store.getId())) {
                if (member.getStatus() == WholesaleStoreMember.Status.ACTIVE && member.getUserId() != null) {
                    recipients.add(member.getUserId());
                }
            }
        }
        return new ArrayList<>(recipients);
    }
}
