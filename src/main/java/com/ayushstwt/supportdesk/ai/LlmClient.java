package com.ayushstwt.supportdesk.ai;

import com.ayushstwt.supportdesk.advisor.AiCall;
import java.time.Duration;
import reactor.core.publisher.Flux;

public interface LlmClient {

    /** Sends a single, stateless turn to the model and returns the reply text. */
    String complete(AiCall call, String systemPrompt, String userMessage);

    /** Sends a turn of a stored conversation: earlier messages are added, and this turn is saved. */
    String complete(AiCall call, String systemPrompt, String userMessage, String conversationId);

    /**
     * Like the session variant of complete, but returns the reply in pieces. All checks run on the
     * thread that subscribes; {@link AiCall#isAdmitted} tells whether a failure came before or after them.
     */
    Flux<String> stream(AiCall call, String systemPrompt, String userMessage, String conversationId,
                        Duration maxDuration);
}
