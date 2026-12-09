package com.catalogstudio.referral.repository;

import com.catalogstudio.referral.entity.UserRewardCoupon;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRewardCouponRepository extends JpaRepository<UserRewardCoupon, Long> {

    Optional<UserRewardCoupon> findByCodeIgnoreCase(String code);

    Optional<UserRewardCoupon> findByReservedForOrder(String reservedForOrder);

    boolean existsByCodeIgnoreCase(String code);

    List<UserRewardCoupon> findByOwner_IdOrderByCreatedAtDesc(Long ownerUserId);

    List<UserRewardCoupon> findByOwner_IdAndStatusOrderByCreatedAtDesc(Long ownerUserId, String status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from UserRewardCoupon c where upper(c.code) = upper(:code)")
    Optional<UserRewardCoupon> lockByCodeIgnoreCase(@Param("code") String code);
}
