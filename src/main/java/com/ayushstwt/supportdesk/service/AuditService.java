package com.ayushstwt.supportdesk.service;

import com.ayushstwt.supportdesk.advisor.AiCall;
import com.ayushstwt.supportdesk.config.AuditProperties;
import com.ayushstwt.supportdesk.entity.AuditLog;
import com.ayushstwt.supportdesk.entity.AuditOutcome;
import com.ayushstwt.supportdesk.repository.AuditLogRepository;
import com.ayushstwt.supportdesk.repository.ChatSessionRepository;
import com.ayushstwt.supportdesk.repository.TenantRepository;
import java.time.Clock;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuditService {

    private final AuditLogRepository repository;
    private final TenantRepository tenantRepository;
    private final ChatSessionRepository sessionRepository;
    private final AuditProperties properties;
    private final Clock clock;

    // Its own transaction, so that the row survives whatever happens to the request
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(AiCall call, AuditOutcome outcome, String errorCode, long latencyMs) {
        AuditLog entry = new AuditLog();
        entry.setTenant(tenantRepository.getReferenceById(call.getTenantId()));
        if (call.getSessionId() != null) {
            entry.setSession(sessionRepository.getReferenceById(call.getSessionId()));
        }
        entry.setAction(call.getAction());
        entry.setOutcome(outcome);
        entry.setErrorCode(errorCode);
        entry.setPromptTokens(call.getPromptTokens());
        entry.setCompletionTokens(call.getCompletionTokens());
        entry.setLatencyMs(latencyMs);
        entry.setPiiMaskedCount(call.getPiiMaskedCount());
        repository.save(entry);
    }

    public int purgeExpired() {
        return repository.purgeBefore(clock.instant().minus(properties.retention()));
    }
}
