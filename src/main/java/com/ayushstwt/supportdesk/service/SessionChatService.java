package com.ayushstwt.supportdesk.service;

import com.ayushstwt.supportdesk.advisor.AiCall;
import com.ayushstwt.supportdesk.ai.LlmClient;
import com.ayushstwt.supportdesk.dto.ChatResponse;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/** One message within a session. Not transactional: no connection is held while waiting for the model. */
@Slf4j
@Service
@RequiredArgsConstructor
public class SessionChatService {

    private final ChatSessionService sessionService;
    private final ConversationStore conversationStore;
    private final PromptService promptService;
    private final LlmClient llmClient;

    public ChatResponse send(Long tenantId, UUID sessionId, String message) {
        SessionLease lease = sessionService.acquire(tenantId, sessionId);
        try {
            // Built on every turn, so knowledge and prompt changes apply to existing sessions
            SystemPrompt systemPrompt = promptService.buildSystemPrompt(tenantId);
            AiCall call = AiCall.inSession(tenantId, lease.sessionId());
            String reply = completeTurn(call, lease, systemPrompt.text(), message);
            sessionService.recordActivity(lease);
            KnowledgeContext knowledge = systemPrompt.knowledge();
            return new ChatResponse(reply, knowledge.usedCount(), knowledge.tokensUsed(), knowledge.truncated());
        } finally {
            sessionService.release(lease);
        }
    }

    // The memory advisor stores the message before calling the model, so a failed call is undone
    private String completeTurn(AiCall call, SessionLease lease, String systemPrompt, String message) {
        long lastSequence = conversationStore.lastSequence(lease.conversationId());
        try {
            return LlmCalls.reply(
                    () -> llmClient.complete(call, systemPrompt, message, lease.conversationId().toString()));
        } catch (RuntimeException failure) {
            try {
                sessionService.discardTurn(lease, lastSequence);
            } catch (RuntimeException cleanupFailure) {
                log.error("Could not remove a failed turn from session {}", lease.conversationId(), cleanupFailure);
            }
            throw failure;
        }
    }
}
