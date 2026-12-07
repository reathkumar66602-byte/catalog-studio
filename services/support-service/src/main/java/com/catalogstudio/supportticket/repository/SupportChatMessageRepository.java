package com.catalogstudio.supportticket.repository;

import com.catalogstudio.supportticket.entity.SupportChatMessage;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SupportChatMessageRepository extends JpaRepository<SupportChatMessage, Long> {

    List<SupportChatMessage> findBySessionIdOrderByCreatedAtAsc(Long sessionId);

    @Query("""
            select count(m) from SupportChatMessage m
            join SupportChatSession s on s.id = m.sessionId
            where s.customerUserId = :userId
              and m.role = com.catalogstudio.supportticket.entity.ChatMessageRole.USER
              and m.createdAt >= :since
            """)
    long countUserMessagesSince(@Param("userId") Long userId, @Param("since") Instant since);
}
