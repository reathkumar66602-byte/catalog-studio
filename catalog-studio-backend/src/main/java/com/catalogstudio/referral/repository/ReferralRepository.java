package com.catalogstudio.referral.repository;

import com.catalogstudio.referral.entity.Referral;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReferralRepository extends JpaRepository<Referral, Long> {
    boolean existsByReferredId(Long referredId);

    Optional<Referral> findByReferred_Id(Long referredUserId);

    List<Referral> findByReferrer_IdOrderByCreatedAtDesc(Long referrerUserId);
}
