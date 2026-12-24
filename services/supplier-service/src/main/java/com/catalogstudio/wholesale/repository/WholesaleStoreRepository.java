package com.catalogstudio.wholesale.repository;

import com.catalogstudio.wholesale.entity.WholesaleStore;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WholesaleStoreRepository extends JpaRepository<WholesaleStore, Long> {

    Optional<WholesaleStore> findByOwnerUserId(Long ownerUserId);

    @Query("""
            SELECT s FROM WholesaleStore s
            WHERE (s.pan IS NOT NULL AND s.pan NOT LIKE 'enc:v2:%')
               OR (s.bankAccountNumber IS NOT NULL AND s.bankAccountNumber NOT LIKE 'enc:v2:%')
            """)
    Page<WholesaleStore> findPlaintextSensitive(Pageable pageable);

    @Query("SELECT s.ownerUserId FROM WholesaleStore s")
    List<Long> findOwnerUserIds();

    Optional<WholesaleStore> findByUuid(UUID uuid);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from WholesaleStore s where s.id = :id")
    Optional<WholesaleStore> lockById(@Param("id") Long id);

    @Query("""
            SELECT s FROM WholesaleStore s
            WHERE (:q IS NULL OR :q = ''
               OR LOWER(s.storeName) LIKE LOWER(CONCAT('%', :q, '%'))
               OR LOWER(COALESCE(s.email, '')) LIKE LOWER(CONCAT('%', :q, '%'))
               OR LOWER(s.gstin) LIKE LOWER(CONCAT('%', :q, '%')))
            """)
    Page<WholesaleStore> searchAdmin(@Param("q") String q, Pageable pageable);

    Optional<WholesaleStore> findBySlug(String slug);

    boolean existsBySlug(String slug);

    boolean existsByGstin(String gstin);

    long countByGstin(String gstin);

    /**
     * Serializes store-create attempts for one GSTIN after the unique GSTIN index
     * was relaxed for super-admin allowlisted numbers.
     */
    @Modifying(flushAutomatically = true)
    @Query(value = "INSERT INTO wholesale_gstin_registry (gstin) VALUES (:gstin) ON CONFLICT (gstin) DO NOTHING",
            nativeQuery = true)
    int ensureGstinRegistry(@Param("gstin") String gstin);

    @Query(value = "SELECT gstin FROM wholesale_gstin_registry WHERE gstin = :gstin FOR UPDATE", nativeQuery = true)
    String lockGstinRegistry(@Param("gstin") String gstin);

    List<WholesaleStore> findByIdIn(Collection<Long> ids);

    Page<WholesaleStore> findByStatus(WholesaleStore.Status status, Pageable pageable);

    @Query("""
            SELECT s FROM WholesaleStore s
            WHERE s.status = com.catalogstudio.wholesale.entity.WholesaleStore.Status.CLOSING
              AND s.deletionVisibleUntil IS NOT NULL
              AND s.deletionVisibleUntil <= :now
            """)
    List<WholesaleStore> findClosingPastVisibility(@Param("now") java.time.Instant now, Pageable pageable);

    @Query("""
            SELECT s FROM WholesaleStore s
            WHERE s.status = com.catalogstudio.wholesale.entity.WholesaleStore.Status.PENDING_PURGE
              AND s.purgeAfter IS NOT NULL
              AND s.purgeAfter <= :now
            """)
    List<WholesaleStore> findDueForPurge(@Param("now") java.time.Instant now, Pageable pageable);

    @Query("""
            SELECT s FROM WholesaleStore s
            WHERE s.status = com.catalogstudio.wholesale.entity.WholesaleStore.Status.ACTIVE
              AND s.id IN (SELECT sc.storeId FROM WholesaleStoreCategory sc WHERE sc.categoryId = :categoryId)
            """)
    Page<WholesaleStore> findActiveByCategory(@Param("categoryId") Long categoryId, Pageable pageable);

    @Modifying(flushAutomatically = true)
    @Query(value = "UPDATE wholesale_stores SET product_count = GREATEST(product_count + :delta, 0), updated_at = NOW() WHERE id = :id",
            nativeQuery = true)
    int adjustProductCount(@Param("id") Long id, @Param("delta") int delta);
}