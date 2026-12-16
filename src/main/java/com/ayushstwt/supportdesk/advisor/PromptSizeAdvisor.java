package com.ayushstwt.supportdesk.advisor;

import com.ayushstwt.supportdesk.service.TokenEstimator;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.stereotype.Component;

/** Estimates the full prompt, history included, for when the provider reports no usage. */
@Component
@RequiredArgsConstructor
public class PromptSizeAdvisor implements CallAdvisor {

    private final TokenEstimator tokenEstimator;

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
        AiCall.of(request).setEstimatedPromptTokens(request.prompt().getInstructions().stream()
                .mapToInt(message -> tokenEstimator.estimate(message.getText()))
                .sum());
        return chain.nextCall(request);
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
