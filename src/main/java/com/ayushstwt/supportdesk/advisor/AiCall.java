package com.ayushstwt.supportdesk.advisor;

import com.ayushstwt.supportdesk.entity.AuditAction;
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

    private int piiMaskedCount;
    private int estimatedPromptTokens;
    private int promptTokens;
    private int completionTokens;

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

    static AiCall of(ChatClientRequest request) {
        return (AiCall) request.context().get(CONTEXT_KEY);
    }
}
