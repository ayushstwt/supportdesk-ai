package com.ayushstwt.supportdesk.advisor;

import com.ayushstwt.supportdesk.service.TokenEstimator;
import com.ayushstwt.supportdesk.service.UsageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.stereotype.Component;

/** Refuses calls once the day's limit is reached, and records what each call used. */
@Slf4j
@Component
@RequiredArgsConstructor
public class UsageAdvisor implements CallAdvisor {

    private final UsageService usageService;
    private final TokenEstimator tokenEstimator;

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
        AiCall call = AiCall.of(request);
        usageService.requireWithinLimit(call.getTenantId());
        ChatClientResponse response = null;
        try {
            response = chain.nextCall(request);
            return response;
        } finally {
            // Also runs for a failed call, which counts as a request without tokens
            record(call, response);
        }
    }

    private void record(AiCall call, ChatClientResponse response) {
        try {
            if (response != null) {
                Usage usage = response.chatResponse() == null ? null
                        : response.chatResponse().getMetadata().getUsage();
                if (usage == null || usage.getTotalTokens() == null || usage.getTotalTokens() == 0) {
                    call.setPromptTokens(call.getEstimatedPromptTokens());
                    call.setCompletionTokens(tokenEstimator.estimate(Replies.text(response)));
                    log.info("No usage from the provider for tenant {}; recording estimated tokens",
                            call.getTenantId());
                } else {
                    call.setPromptTokens(usage.getPromptTokens());
                    call.setCompletionTokens(usage.getCompletionTokens());
                }
            }
            usageService.record(call.getTenantId(), call.getPromptTokens(), call.getCompletionTokens());
        } catch (RuntimeException e) {
            // The reply or the original failure matters more than the counter
            log.warn("Could not record usage for tenant {}: {}", call.getTenantId(), e.getClass().getSimpleName());
        }
    }

    @Override
    public String getName() {
        return "usage";
    }

    @Override
    public int getOrder() {
        return AdvisorOrder.USAGE;
    }
}
