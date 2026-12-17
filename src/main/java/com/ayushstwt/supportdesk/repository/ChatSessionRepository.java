package com.ayushstwt.supportdesk.repository;

import com.ayushstwt.supportdesk.entity.ChatSession;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

/**
 * State changes are single conditional updates, so that concurrent requests and the sweep cannot
 * overwrite each other. Bulk updates skip entity callbacks, hence the explicit updatedOn.
 */
public interface ChatSessionRepository extends JpaRepository<ChatSession, Long>,
        JpaSpecificationExecutor<ChatSession> {

    Optional<ChatSession> findByTenantIdAndConversationId(Long tenantId, UUID conversationId);

    @Query("""
            select count(s) from ChatSession s
            where s.tenant.id = :tenantId and s.createdOn >= :start and s.createdOn < :end
            """)
    long countCreatedBetween(@Param("tenantId") Long tenantId, @Param("start") Instant start,
                             @Param("end") Instant end);

    @Transactional
    @Modifying(clearAutomatically = true)
    @Query("""
            update ChatSession s set s.leaseToken = :token, s.leaseUntil = :until, s.updatedOn = :now
            where s.id = :id and s.status = com.ayushstwt.supportdesk.entity.SessionStatus.ACTIVE
              and s.lastActivityAt >= :idleBefore and (s.leaseUntil is null or s.leaseUntil < :now)
            """)
    int claim(@Param("id") Long id, @Param("token") UUID token, @Param("until") Instant until,
              @Param("now") Instant now, @Param("idleBefore") Instant idleBefore);

    /** Returns 1 while the caller still holds the lease, and locks the row until the transaction ends. */
    @Transactional
    @Modifying(clearAutomatically = true)
    @Query("update ChatSession s set s.updatedOn = :now where s.id = :id and s.leaseToken = :token")
    int lockLease(@Param("id") Long id, @Param("token") UUID token, @Param("now") Instant now);

    @Transactional
    @Modifying(clearAutomatically = true)
    @Query("""
            update ChatSession s set s.leaseToken = null, s.leaseUntil = null, s.updatedOn = :now
            where s.id = :id and s.leaseToken = :token
            """)
    int release(@Param("id") Long id, @Param("token") UUID token, @Param("now") Instant now);

    @Transactional
    @Modifying(clearAutomatically = true)
    @Query("""
            update ChatSession s set s.lastActivityAt = :now, s.updatedOn = :now
            where s.id = :id and s.leaseToken = :token
              and s.status = com.ayushstwt.supportdesk.entity.SessionStatus.ACTIVE
            """)
    int recordActivity(@Param("id") Long id, @Param("token") UUID token, @Param("now") Instant now);

    @Transactional
    @Modifying(clearAutomatically = true)
    @Query("""
            update ChatSession s set s.status = com.ayushstwt.supportdesk.entity.SessionStatus.CLOSED,
              s.closedAt = :now, s.updatedOn = :now
            where s.id = :id and s.status = com.ayushstwt.supportdesk.entity.SessionStatus.ACTIVE
            """)
    int close(@Param("id") Long id, @Param("now") Instant now);

    @Transactional
    @Modifying(clearAutomatically = true)
    @Query("""
            update ChatSession s set s.status = com.ayushstwt.supportdesk.entity.SessionStatus.EXPIRED,
              s.closedAt = :now, s.updatedOn = :now
            where s.id = :id and s.status = com.ayushstwt.supportdesk.entity.SessionStatus.ACTIVE
              and s.lastActivityAt < :idleBefore and (s.leaseUntil is null or s.leaseUntil < :now)
            """)
    int expireIfIdle(@Param("id") Long id, @Param("now") Instant now, @Param("idleBefore") Instant idleBefore);

    @Transactional
    @Modifying(clearAutomatically = true)
    @Query("""
            update ChatSession s set s.status = com.ayushstwt.supportdesk.entity.SessionStatus.EXPIRED,
              s.closedAt = :now, s.updatedOn = :now
            where s.status = com.ayushstwt.supportdesk.entity.SessionStatus.ACTIVE
              and s.lastActivityAt < :idleBefore and (s.leaseUntil is null or s.leaseUntil < :now)
            """)
    int expireAllIdle(@Param("now") Instant now, @Param("idleBefore") Instant idleBefore);
}
