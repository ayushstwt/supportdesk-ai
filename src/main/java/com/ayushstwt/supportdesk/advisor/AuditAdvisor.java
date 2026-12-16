package com.ayushstwt.supportdesk.advisor;

import com.ayushstwt.supportdesk.constants.ErrorMessages;
import com.ayushstwt.supportdesk.entity.AuditOutcome;
import com.ayushstwt.supportdesk.exception.BaseException;
import com.ayushstwt.supportdesk.service.AuditService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/** The outermost advisor: writes one audit row for every call, however it ends. */
@Slf4j
@Component
@RequiredArgsConstructor
public class AuditAdvisor implements CallAdvisor {

    private final AuditService auditService;

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
        long start = System.nanoTime();
        // Stays when something other than one of our exceptions ends the call
        ErrorMessages error = ErrorMessages.E008;
        try {
            ChatClientResponse response = chain.nextCall(request);
            // An empty reply is reported to the client as a provider failure
            if (StringUtils.hasText(Replies.text(response))) {
                error = null;
            }
            return response;
        } catch (BaseException e) {
            error = e.getErrorMessage();
            throw e;
        } finally {
            write(AiCall.of(request), error, (System.nanoTime() - start) / 1_000_000);
        }
    }

    private void write(AiCall call, ErrorMessages error, long latencyMs) {
        try {
            auditService.record(call, outcome(error), error == null ? null : error.name(), latencyMs);
        } catch (RuntimeException e) {
            log.warn("Could not write the audit row for tenant {}: {}", call.getTenantId(),
                    e.getClass().getSimpleName());
        }
    }

    private static AuditOutcome outcome(ErrorMessages error) {
        return switch (error) {
            case null -> AuditOutcome.SUCCESS;
            case E006 -> AuditOutcome.RATE_LIMITED;
            case E007 -> AuditOutcome.BLOCKED_GUARDRAIL;
            default -> AuditOutcome.PROVIDER_ERROR;
        };
    }

    @Override
    public String getName() {
        return "audit";
    }

    @Override
    public int getOrder() {
        return AdvisorOrder.AUDIT;
    }
}
