package com.ayushstwt.supportdesk.ai;

import com.ayushstwt.supportdesk.advisor.AiCall;

public interface LlmClient {

    /** Sends a single, stateless turn to the model and returns the reply text. */
    String complete(AiCall call, String systemPrompt, String userMessage);

    /** Sends a turn of a stored conversation: earlier messages are added, and this turn is saved. */
    String complete(AiCall call, String systemPrompt, String userMessage, String conversationId);
}
