package com.catalogstudio.shoot.repository;

import com.catalogstudio.shoot.entity.ProductShoot;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductShootRepository extends JpaRepository<ProductShoot, Long> {

    @EntityGraph(attributePaths = "images")
    Optional<ProductShoot> findByUuidAndUser_Id(UUID uuid, Long userId);

    @EntityGraph(attributePaths = "images")
    List<ProductShoot> findTop12ByUser_IdOrderByCreatedAtDesc(Long userId);

    @EntityGraph(attributePaths = "images")
    List<ProductShoot> findByUser_Id(Long userId);

    /**
     * Counts generated shoot photos this month plus planned photos of recent in-flight PENDING shoots
     * so parallel tabs cannot double-spend quota while failed shoots never penalize the user.
     */
    @Query(value = """
            SELECT COALESCE(SUM(
                CASE
                    WHEN s.status = 'PENDING' AND s.created_at >= :pendingCutoff THEN GREATEST(s.planned_photos, 1)
                    WHEN s.status IN ('COMPLETED', 'PARTIAL') THEN (
                        SELECT COUNT(*)
                        FROM product_shoot_images i
                        WHERE i.shoot_id = s.id AND i.is_generated = TRUE
                    )
                    ELSE 0
                END
            ), 0)
            FROM product_shoots s
            WHERE s.user_id = :userId
              AND s.created_at >= :monthStart
            """, nativeQuery = true)
    long countUsedShootPhotosSince(
            @Param("userId") Long userId,
            @Param("monthStart") Instant monthStart,
            @Param("pendingCutoff") Instant pendingCutoff
    );

    @Query(value = "SELECT 1 FROM (SELECT pg_advisory_xact_lock(:lockKey)) t", nativeQuery = true)
    Integer acquireQuotaLock(@Param("lockKey") long lockKey);
}
