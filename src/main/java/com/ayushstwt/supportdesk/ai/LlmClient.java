package com.ayushstwt.supportdesk.ai;

public interface LlmClient {

    /** Sends a single, stateless turn to the model and returns the reply text. */
    String complete(String systemPrompt, String userMessage);
}
