package com.ayushstwt.supportdesk.advisor;

import com.ayushstwt.supportdesk.pii.PiiMasker;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisor;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisorChain;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

/**
 * Masks the customer's message before the model and the memory advisor see it. The system prompt and
 * knowledge are the tenant's own text and are not changed.
 */
@Component
@RequiredArgsConstructor
public class PiiMaskingAdvisor implements CallAdvisor, StreamAdvisor {

    private final PiiMasker masker;

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
        return chain.nextCall(masked(request));
    }

    @Override
    public Flux<ChatClientResponse> adviseStream(ChatClientRequest request, StreamAdvisorChain chain) {
        return chain.nextStream(masked(request));
    }

    private ChatClientRequest masked(ChatClientRequest request) {
        PiiMasker.Result result = masker.mask(request.prompt().getUserMessage().getText());
        if (result.count() == 0) {
            return request;
        }
        AiCall.of(request).setPiiMaskedCount(result.count());
        return request.mutate()
                .prompt(request.prompt()
                        .augmentUserMessage(message -> message.mutate().text(result.text()).build()))
                .build();
    }

    @Override
    public String getName() {
        return "piiMasking";
    }

    @Override
    public int getOrder() {
        return AdvisorOrder.PII;
    }
}
