package com.ayushstwt.supportdesk.service;

import com.ayushstwt.supportdesk.advisor.AiCall;
import com.ayushstwt.supportdesk.ai.LlmClient;
import com.ayushstwt.supportdesk.dto.ChatResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Not transactional on purpose: no database connection is held while waiting for the model. */
@Service
@RequiredArgsConstructor
public class ChatService {

    private final PromptService promptService;
    private final LlmClient llmClient;

    public ChatResponse chat(Long tenantId, String message) {
        SystemPrompt systemPrompt = promptService.buildSystemPrompt(tenantId);
        String reply = LlmCalls.reply(() -> llmClient.complete(AiCall.stateless(tenantId), systemPrompt.text(), message));
        KnowledgeContext knowledge = systemPrompt.knowledge();
        return new ChatResponse(reply, knowledge.usedCount(), knowledge.tokensUsed(), knowledge.truncated());
    }
}
