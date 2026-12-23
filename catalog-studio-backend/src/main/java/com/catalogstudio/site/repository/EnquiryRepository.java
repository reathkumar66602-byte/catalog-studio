package com.catalogstudio.site.repository;

import com.catalogstudio.site.entity.Enquiry;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EnquiryRepository extends JpaRepository<Enquiry, Long> {
    Optional<Enquiry> findByUuid(UUID uuid);

    Page<Enquiry> findAllByOrderByCreatedAtDesc(Pageable pageable);

    Page<Enquiry> findByStatusOrderByCreatedAtDesc(String status, Pageable pageable);

    @Query("""
            SELECT e.status, COUNT(e)
            FROM Enquiry e
            GROUP BY e.status
            """)
    List<Object[]> countGroupedByStatus();

    @Query("""
            SELECT e FROM Enquiry e
            WHERE (:status = '' OR e.status = :status)
              AND (
                    :q = ''
                    OR LOWER(e.name) LIKE LOWER(CONCAT('%', :q, '%'))
                    OR LOWER(e.email) LIKE LOWER(CONCAT('%', :q, '%'))
                    OR LOWER(COALESCE(e.subject, '')) LIKE LOWER(CONCAT('%', :q, '%'))
                    OR LOWER(COALESCE(e.storeName, '')) LIKE LOWER(CONCAT('%', :q, '%'))
                    OR COALESCE(e.phone, '') LIKE CONCAT('%', :q, '%')
                    OR LOWER(e.message) LIKE LOWER(CONCAT('%', :q, '%'))
                  )
            """)
    Page<Enquiry> searchInbox(@Param("status") String status, @Param("q") String q, Pageable pageable);
}
