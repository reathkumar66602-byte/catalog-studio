package com.catalogstudio.referral.repository;

import com.catalogstudio.referral.entity.CouponProgramSettings;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CouponProgramSettingsRepository extends JpaRepository<CouponProgramSettings, Long> {
    Optional<CouponProgramSettings> findBySettingsKey(String settingsKey);
}
