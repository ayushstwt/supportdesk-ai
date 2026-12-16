package com.ayushstwt.supportdesk.service;

import com.ayushstwt.supportdesk.config.SessionProperties;
import com.ayushstwt.supportdesk.constants.ErrorMessages;
import com.ayushstwt.supportdesk.dto.SessionMessageResponse;
import com.ayushstwt.supportdesk.dto.SessionResponse;
import com.ayushstwt.supportdesk.entity.ChatSession;
import com.ayushstwt.supportdesk.entity.SessionStatus;
import com.ayushstwt.supportdesk.exception.ResourceNotFoundException;
import com.ayushstwt.supportdesk.exception.ServiceException;
import com.ayushstwt.supportdesk.repository.ChatSessionRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * Session lifecycle. Methods that change state are deliberately not wrapped in one transaction:
 * each conditional update commits on its own, so an expiry is kept even when the request then fails.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChatSessionService {

    private static final int PURGE_BATCH = 500;

    private final ChatSessionRepository repository;
    private final TenantService tenantService;
    private final ConversationStore conversationStore;
    private final AuditService auditService;
    private final UsageService usageService;
    private final SessionProperties properties;

    public SessionResponse create(Long tenantId, String customerRef) {
        ChatSession session = new ChatSession();
        session.setTenant(tenantService.require(tenantId));
        session.setCustomerRef(customerRef);
        session.setConversationId(UUID.randomUUID());
        session.setStatus(SessionStatus.ACTIVE);
        session.setLastActivityAt(now());
        return SessionResponse.from(tenantId, repository.save(session));
    }

    public SessionResponse get(Long tenantId, UUID sessionId) {
        expireIfIdle(require(tenantId, sessionId));
        return SessionResponse.from(tenantId, require(tenantId, sessionId));
    }

    public Page<SessionResponse> list(Long tenantId, SessionStatus status, String customerRef, Pageable pageable) {
        tenantService.require(tenantId);
        Specification<ChatSession> filter = (root, query, builder) ->
                builder.equal(root.get("tenant").get("id"), tenantId);
        if (status != null) {
            filter = filter.and((root, query, builder) -> builder.equal(root.get("status"), status));
        }
        if (StringUtils.hasText(customerRef)) {
            filter = filter.and((root, query, builder) -> builder.equal(root.get("customerRef"), customerRef));
        }
        return repository.findAll(filter, pageable).map(session -> SessionResponse.from(tenantId, session));
    }

    @Transactional(readOnly = true)
    public Page<SessionMessageResponse> history(Long tenantId, UUID sessionId, Pageable pageable) {
        require(tenantId, sessionId);
        return conversationStore.history(sessionId, pageable);
    }

    public SessionResponse close(Long tenantId, UUID sessionId) {
        ChatSession session = require(tenantId, sessionId);
        requireUsable(session);
        if (repository.close(session.getId(), now()) == 0) {
            // Ended by another request in the meantime
            requireUsable(require(tenantId, sessionId));
        }
        return SessionResponse.from(tenantId, require(tenantId, sessionId));
    }

    /** Claims the session for one message, or explains why that is not possible. */
    SessionLease acquire(Long tenantId, UUID sessionId) {
        ChatSession session = require(tenantId, sessionId);
        requireUsable(session);
        UUID token = UUID.randomUUID();
        Instant now = now();
        if (repository.claim(session.getId(), token, now.plus(properties.messageLease()), now,
                idleBefore(now)) == 0) {
            requireUsable(require(tenantId, sessionId));
            throw new ServiceException(ErrorMessages.E012);
        }
        return new SessionLease(session.getId(), sessionId, token);
    }

    void recordActivity(SessionLease lease) {
        repository.recordActivity(lease.sessionId(), lease.token(), now());
    }

    void release(SessionLease lease) {
        repository.release(lease.sessionId(), lease.token(), now());
    }

    /** Removes what a failed turn stored, but only while this request still owns the session. */
    @Transactional
    public void discardTurn(SessionLease lease, long lastSequenceBefore) {
        if (repository.lockLease(lease.sessionId(), lease.token(), now()) == 1) {
            conversationStore.deleteEventsAfter(lease.conversationId(), lastSequenceBefore);
        }
    }

    @Scheduled(fixedDelayString = "${supportdesk.session.sweep-interval:5m}",
            initialDelayString = "${supportdesk.session.sweep-interval:5m}")
    public void sweep() {
        Instant now = now();
        int expired = repository.expireAllIdle(now, idleBefore(now));
        List<UUID> purgeable = conversationStore.findPurgeable(now.minus(properties.memoryRetention()), now,
                PURGE_BATCH);
        purgeable.forEach(conversationStore::delete);
        int auditRows = auditService.purgeExpired();
        int usageRows = usageService.purgeExpired();
        if (auditRows > 0 || usageRows > 0) {
            log.info("Removed {} old audit rows and {} old usage records", auditRows, usageRows);
        }
        if (expired > 0 || !purgeable.isEmpty()) {
            log.info("Session sweep expired {} sessions and removed the messages of {}", expired, purgeable.size());
        }
    }

    // A session of another tenant is indistinguishable from a missing one
    private ChatSession require(Long tenantId, UUID sessionId) {
        return repository.findByTenantIdAndConversationId(tenantId, sessionId)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.E002, sessionId));
    }

    private void requireUsable(ChatSession session) {
        if (session.getStatus() == SessionStatus.CLOSED) {
            throw new ServiceException(ErrorMessages.E011);
        }
        if (session.getStatus() == SessionStatus.EXPIRED || expireIfIdle(session)) {
            throw new ServiceException(ErrorMessages.E003);
        }
    }

    private boolean expireIfIdle(ChatSession session) {
        Instant now = now();
        return session.getStatus() == SessionStatus.ACTIVE
                && repository.expireIfIdle(session.getId(), now, idleBefore(now)) == 1;
    }

    private Instant idleBefore(Instant now) {
        return now.minus(properties.idleTimeout());
    }

    private static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }
}
