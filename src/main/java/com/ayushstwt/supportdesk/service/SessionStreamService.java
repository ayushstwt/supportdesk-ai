package com.ayushstwt.supportdesk.service;

import com.ayushstwt.supportdesk.advisor.AiCall;
import com.ayushstwt.supportdesk.advisor.StreamEnding;
import com.ayushstwt.supportdesk.ai.LlmClient;
import com.ayushstwt.supportdesk.config.StreamProperties;
import com.ayushstwt.supportdesk.constants.ErrorMessages;
import com.ayushstwt.supportdesk.dto.StreamDoneEvent;
import com.ayushstwt.supportdesk.dto.StreamErrorEvent;
import com.ayushstwt.supportdesk.dto.StreamTokenEvent;
import com.ayushstwt.supportdesk.exception.BaseException;
import java.io.IOException;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import reactor.core.Disposable;
import reactor.core.Disposables;
import reactor.core.publisher.BaseSubscriber;
import reactor.core.publisher.Flux;
import reactor.core.scheduler.Schedulers;

/**
 * One message within a session, answered as server-sent events. Every check runs on the request
 * thread before this returns, so a refusal is an ordinary exception. After that the response has
 * started, and a failure can only be reported as an event.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SessionStreamService {

    private final ChatSessionService sessionService;
    private final ConversationStore conversationStore;
    private final PromptService promptService;
    private final LlmClient llmClient;
    private final StreamProperties properties;

    public SseEmitter send(Long tenantId, UUID sessionId, String message) {
        SessionLease lease = sessionService.acquire(tenantId, sessionId);
        Turn turn;
        Flux<String> reply;
        try {
            SystemPrompt systemPrompt = promptService.buildSystemPrompt(tenantId);
            AiCall call = AiCall.inSession(tenantId, lease.sessionId());
            turn = new Turn(call, lease, systemPrompt.knowledge(),
                    conversationStore.lastSequence(lease.conversationId()));
            reply = llmClient.stream(call, systemPrompt.text(), message, lease.conversationId().toString(),
                    properties.maxDuration());
        } catch (RuntimeException e) {
            sessionService.release(lease);
            throw e;
        }
        return turn.start(reply);
    }

    /** Receives the reply. Whoever decides the ending, see {@link AiCall#tryEnd}, also cleans up. */
    @RequiredArgsConstructor
    private final class Turn extends BaseSubscriber<String> {

        private final AiCall call;
        private final SessionLease lease;
        private final KnowledgeContext knowledge;
        private final long lastSequence;

        // The container's own timeout is off: the maximum duration replaces it
        private final SseEmitter emitter = new SseEmitter(0L);
        private final Disposable.Composite timers = Disposables.composite();
        private BaseException refusal;

        SseEmitter start(Flux<String> reply) {
            emitter.onError(failure -> clientGone());
            emitter.onCompletion(this::clientGone);
            // Runs all checks on this thread, stores the message and sends the request to the model
            reply.subscribe(this);
            if (refusal != null) {
                throw refusal;
            }
            timers.add(Schedulers.parallel().schedule(() -> onWorker(this::timeOut),
                    properties.maxDuration().toMillis(), TimeUnit.MILLISECONDS));
            Duration pause = properties.keepAliveInterval();
            timers.add(Schedulers.parallel().schedulePeriodically(() -> onWorker(this::keepAlive),
                    pause.toMillis(), pause.toMillis(), TimeUnit.MILLISECONDS));
            return emitter;
        }

        // The timer threads must not block, and these tasks use the database and the network
        private void onWorker(Runnable task) {
            Schedulers.boundedElastic().schedule(task);
        }

        @Override
        protected void hookOnNext(String text) {
            if (!send(SseEmitter.event().name("token").data(new StreamTokenEvent(text), MediaType.APPLICATION_JSON))) {
                clientGone();
            }
        }

        /** The reply is stored by now. */
        @Override
        protected void hookOnComplete() {
            try {
                sessionService.recordActivity(lease);
            } catch (RuntimeException e) {
                log.warn("Could not record activity of session {}: {}", lease.conversationId(),
                        e.getClass().getSimpleName());
            }
            finish();
            sendLast("done", new StreamDoneEvent(knowledge.usedCount(), knowledge.tokensUsed(),
                    knowledge.truncated(), call.getPromptTokens(), call.getCompletionTokens(),
                    call.isTokensEstimated()));
        }

        @Override
        protected void hookOnError(Throwable failure) {
            // False when the reply was complete but could not be stored, which is a failure as well
            boolean first = call.tryEnd(StreamEnding.FAILED);
            if (!first && call.getEnding() != StreamEnding.COMPLETED) {
                return;
            }
            BaseException error = LlmCalls.toApplicationError(failure);
            discard();
            finish();
            if (!call.isAdmitted()) {
                refusal = error;
                return;
            }
            // The type only: a provider's message can quote the conversation
            log.error("{}: streamed reply of session {} failed: {}", error.getErrorMessage().name(),
                    lease.conversationId(), LlmCalls.unwrap(failure).getClass().getSimpleName());
            sendLast("error", new StreamErrorEvent(error.getErrorMessage().name(), error.getMessage()));
        }

        private void timeOut() {
            if (call.tryEnd(StreamEnding.TIMED_OUT)) {
                // Records usage and the audit row
                cancel();
                discard();
                finish();
                ErrorMessages error = ErrorMessages.E017;
                log.error("{}: streamed reply of session {} took longer than {}", error.name(),
                        lease.conversationId(), properties.maxDuration());
                sendLast("error", new StreamErrorEvent(error.name(), error.getMessage()));
            }
        }

        // Also called after every normal end, where it does nothing
        private void clientGone() {
            if (call.tryEnd(StreamEnding.CLIENT_CANCELLED)) {
                cancel();
                discard();
                finish();
                log.info("Client left during a streamed reply of session {}", lease.conversationId());
                emitter.complete();
            }
        }

        private void keepAlive() {
            if (!send(SseEmitter.event().comment("keep-alive"))) {
                clientGone();
            }
        }

        // The question goes too: a question without an answer would confuse the next turn
        private void discard() {
            try {
                sessionService.discardTurn(lease, lastSequence);
            } catch (RuntimeException e) {
                log.error("Could not remove an unfinished turn from session {}", lease.conversationId(), e);
            }
        }

        // Before the last event, so that a client which reacts to it finds the session free
        private void finish() {
            timers.dispose();
            try {
                sessionService.release(lease);
            } catch (RuntimeException e) {
                log.error("Could not release session {}; its lease will expire", lease.conversationId(), e);
            }
        }

        /** Returns false when the client can no longer be reached. */
        private boolean send(SseEmitter.SseEventBuilder event) {
            synchronized (emitter) {
                // Nothing may follow the last event
                if (call.getEnding() != null) {
                    return true;
                }
                return trySend(event);
            }
        }

        private void sendLast(String name, Object data) {
            synchronized (emitter) {
                trySend(SseEmitter.event().name(name).data(data, MediaType.APPLICATION_JSON));
                emitter.complete();
            }
        }

        private boolean trySend(SseEmitter.SseEventBuilder event) {
            try {
                emitter.send(event);
                return true;
            } catch (IOException | IllegalStateException e) {
                return false;
            }
        }
    }
}
