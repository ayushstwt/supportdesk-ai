package com.ayushstwt.supportdesk.service;

import com.ayushstwt.supportdesk.ai.LlmClient;
import com.ayushstwt.supportdesk.constants.ErrorMessages;
import com.ayushstwt.supportdesk.dto.ChatResponse;
import com.ayushstwt.supportdesk.exception.AiRateLimitException;
import com.ayushstwt.supportdesk.exception.ServiceException;
import com.openai.errors.RateLimitException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/** Not transactional on purpose: no database connection is held while waiting for the model. */
@Service
@RequiredArgsConstructor
public class ChatService {

    private final PromptService promptService;
    private final LlmClient llmClient;

    public ChatResponse chat(Long tenantId, String message) {
        SystemPrompt systemPrompt = promptService.buildSystemPrompt(tenantId);
        String reply;
        try {
            reply = llmClient.complete(systemPrompt.text(), message);
        } catch (RateLimitException e) {
            throw new AiRateLimitException(retryAfter(e), e);
        } catch (RuntimeException e) {
            throw new ServiceException(ErrorMessages.E008, e);
        }
        if (!StringUtils.hasText(reply)) {
            throw new ServiceException(ErrorMessages.E008);
        }
        KnowledgeContext knowledge = systemPrompt.knowledge();
        return new ChatResponse(reply, knowledge.usedCount(), knowledge.tokensUsed(), knowledge.truncated());
    }

    // Only a delay in seconds or an HTTP date is passed on to the client
    private static String retryAfter(RateLimitException e) {
        return e.headers().values("retry-after").stream()
                .filter(value -> value.matches("\\d{1,6}|[A-Z][a-z]{2}, \\d{2} [A-Z][a-z]{2} \\d{4} [0-9:]{8} GMT"))
                .findFirst()
                .orElse(null);
    }
}
