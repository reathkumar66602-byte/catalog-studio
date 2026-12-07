package com.catalogstudio.wholesale.repository;

import com.catalogstudio.wholesale.entity.WholesaleOtpChallenge;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WholesaleOtpChallengeRepository extends JpaRepository<WholesaleOtpChallenge, Long> {
    Optional<WholesaleOtpChallenge> findByUuid(UUID uuid);
}
