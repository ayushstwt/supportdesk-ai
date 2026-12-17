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
import org.springframework.ai.chat.client.advisor.api.StreamAdvisor;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisorChain;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import reactor.core.publisher.Flux;

/** The outermost advisor: writes one audit row for every call, however it ends. */
@Slf4j
@Component
@RequiredArgsConstructor
public class AuditAdvisor implements CallAdvisor, StreamAdvisor {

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
            write(AiCall.of(request), outcome(error), error, start);
        }
    }

    @Override
    public Flux<ChatClientResponse> adviseStream(ChatClientRequest request, StreamAdvisorChain chain) {
        AiCall call = AiCall.of(request);
        long start = System.nanoTime();
        // Runs once, however the stream ends, and before the client hears of it
        return Flux.using(StreamResult::new,
                result -> chain.nextStream(request).doOnComplete(result::succeeded).doOnError(result::failed),
                result -> writeStream(call, result, start), true);
    }

    private void writeStream(AiCall call, StreamResult result, long start) {
        if (result.ended) {
            write(call, outcome(result.error), result.error, start);
        } else if (call.getEnding() == StreamEnding.TIMED_OUT) {
            write(call, AuditOutcome.PROVIDER_ERROR, ErrorMessages.E017, start);
        } else {
            write(call, AuditOutcome.CLIENT_CANCELLED, null, start);
        }
    }

    private void write(AiCall call, AuditOutcome outcome, ErrorMessages error, long start) {
        try {
            auditService.record(call, outcome, error == null ? null : error.name(),
                    (System.nanoTime() - start) / 1_000_000);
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

    /** Stays not ended when the stream is cancelled. */
    private static final class StreamResult {

        private volatile ErrorMessages error;
        private volatile boolean ended;

        void succeeded() {
            ended = true;
        }

        void failed(Throwable failure) {
            error = failure instanceof BaseException e ? e.getErrorMessage() : ErrorMessages.E008;
            ended = true;
        }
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
