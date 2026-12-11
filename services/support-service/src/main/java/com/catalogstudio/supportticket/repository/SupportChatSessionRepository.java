package com.catalogstudio.supportticket.repository;

import com.catalogstudio.supportticket.entity.SupportChatSession;
import java.time.Instant;
import java.util.*;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SupportChatSessionRepository extends JpaRepository<SupportChatSession, Long> {

    Optional<SupportChatSession> findByUuid(UUID uuid);
    Optional<SupportChatSession> findByUuidAndCustomerUserId(UUID uuid, Long customerUserId);

    @Modifying
    @Query("delete from SupportChatSession s where s.updatedAt < :cutoff")
    int deleteSessionsOlderThan(@Param("cutoff") Instant cutoff);

}
