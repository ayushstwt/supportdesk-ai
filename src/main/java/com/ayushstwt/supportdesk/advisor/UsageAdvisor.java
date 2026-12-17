package com.ayushstwt.supportdesk.advisor;

import com.ayushstwt.supportdesk.service.TokenEstimator;
import com.ayushstwt.supportdesk.service.UsageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisor;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisorChain;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

/** Refuses calls once the day's limit is reached, and records what each call used. */
@Slf4j
@Component
@RequiredArgsConstructor
public class UsageAdvisor implements CallAdvisor, StreamAdvisor {

    private final UsageService usageService;
    private final TokenEstimator tokenEstimator;

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
        AiCall call = AiCall.of(request);
        usageService.requireWithinLimit(call.getTenantId());
        Received received = new Received();
        try {
            ChatClientResponse response = chain.nextCall(request);
            received.add(response);
            return response;
        } finally {
            // Also runs for a failed call, which counts as a request without tokens
            record(call, received);
        }
    }

    @Override
    public Flux<ChatClientResponse> adviseStream(ChatClientRequest request, StreamAdvisorChain chain) {
        AiCall call = AiCall.of(request);
        usageService.requireWithinLimit(call.getTenantId());
        // Runs once, however the stream ends, and before the audit advisor hears of it
        return Flux.using(Received::new, received -> chain.nextStream(request).doOnNext(received::add),
                received -> record(call, received), true);
    }

    private void record(AiCall call, Received received) {
        try {
            if (received.any) {
                Usage usage = received.usage;
                if (usage == null) {
                    call.setPromptTokens(call.getEstimatedPromptTokens());
                    call.setCompletionTokens(tokenEstimator.estimate(received.text.toString()));
                    call.setTokensEstimated(true);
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

    /** What has arrived so far. A stream is cancelled from another thread than the one that fills this. */
    private static final class Received {

        private final StringBuffer text = new StringBuffer();
        private volatile Usage usage;
        private volatile boolean any;

        void add(ChatClientResponse response) {
            any = true;
            text.append(Replies.text(response));
            Usage reported = response.chatResponse() == null ? null
                    : response.chatResponse().getMetadata().getUsage();
            // In a stream only the last part reports it
            if (reported != null && reported.getTotalTokens() != null && reported.getTotalTokens() > 0) {
                usage = reported;
            }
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
