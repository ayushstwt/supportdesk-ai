package com.ayushstwt.supportdesk.advisor;

import com.ayushstwt.supportdesk.entity.AuditAction;
import java.util.concurrent.atomic.AtomicReference;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import org.springframework.ai.chat.client.ChatClientRequest;

/**
 * Facts about one model call. It travels in the advisor context, which is copied shallowly, so what
 * an inner advisor records here is visible to the outer ones.
 */
@Getter
@Setter
public class AiCall {

    public static final String CONTEXT_KEY = "supportdesk.aiCall";

    private final Long tenantId;
    /** Database id of the chat session, or null for a stateless call. */
    private final Long sessionId;
    private final AuditAction action;

    // Volatile, because a stream ends on another thread than the one it started on
    private volatile int piiMaskedCount;
    private volatile int estimatedPromptTokens;
    private volatile int promptTokens;
    private volatile int completionTokens;
    /** True when the provider sent no token counts. */
    private volatile boolean tokensEstimated;

    /** Streamed calls only: true once every check has passed and the model is about to be called. */
    @Setter(AccessLevel.NONE)
    private volatile boolean admitted;
    @Getter(AccessLevel.NONE)
    private final AtomicReference<StreamEnding> ending = new AtomicReference<>();

    private AiCall(Long tenantId, Long sessionId, AuditAction action) {
        this.tenantId = tenantId;
        this.sessionId = sessionId;
        this.action = action;
    }

    public static AiCall stateless(Long tenantId) {
        return new AiCall(tenantId, null, AuditAction.CHAT_STATELESS);
    }

    public static AiCall inSession(Long tenantId, Long sessionId) {
        return new AiCall(tenantId, sessionId, AuditAction.CHAT_SESSION);
    }

    void admit() {
        admitted = true;
    }

    /** Decides how a streamed call ends. Returns false when that was decided before. */
    public boolean tryEnd(StreamEnding how) {
        return ending.compareAndSet(null, how);
    }

    /** How the streamed call ended, or null while it is running. */
    public StreamEnding getEnding() {
        return ending.get();
    }

    static AiCall of(ChatClientRequest request) {
        return (AiCall) request.context().get(CONTEXT_KEY);
    }
}
