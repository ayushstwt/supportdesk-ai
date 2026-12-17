package com.ayushstwt.supportdesk.advisor;

import com.ayushstwt.supportdesk.service.TokenEstimator;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisor;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisorChain;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

/** Estimates the full prompt, history included, for when the provider reports no usage. */
@Component
@RequiredArgsConstructor
public class PromptSizeAdvisor implements CallAdvisor, StreamAdvisor {

    private final TokenEstimator tokenEstimator;

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
        estimate(request);
        return chain.nextCall(request);
    }

    @Override
    public Flux<ChatClientResponse> adviseStream(ChatClientRequest request, StreamAdvisorChain chain) {
        estimate(request);
        return chain.nextStream(request);
    }

    private void estimate(ChatClientRequest request) {
        AiCall.of(request).setEstimatedPromptTokens(request.prompt().getInstructions().stream()
                .mapToInt(message -> tokenEstimator.estimate(message.getText()))
                .sum());
    }

    @Override
    public String getName() {
        return "promptSize";
    }

    @Override
    public int getOrder() {
        return AdvisorOrder.PROMPT_SIZE;
    }
}
