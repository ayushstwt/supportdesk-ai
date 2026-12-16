package com.ayushstwt.supportdesk.advisor;

import com.ayushstwt.supportdesk.pii.PiiMasker;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.stereotype.Component;

/**
 * Masks the customer's message before the model and the memory advisor see it. The system prompt and
 * knowledge are the tenant's own text and are not changed.
 */
@Component
@RequiredArgsConstructor
public class PiiMaskingAdvisor implements CallAdvisor {

    private final PiiMasker masker;

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
        PiiMasker.Result result = masker.mask(request.prompt().getUserMessage().getText());
        if (result.count() == 0) {
            return chain.nextCall(request);
        }
        AiCall.of(request).setPiiMaskedCount(result.count());
        return chain.nextCall(request.mutate()
                .prompt(request.prompt()
                        .augmentUserMessage(message -> message.mutate().text(result.text()).build()))
                .build());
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
