package com.ayushstwt.supportdesk.ai;

public interface LlmClient {

    /** Sends a single, stateless turn to the model and returns the reply text. */
    String complete(String systemPrompt, String userMessage);

    /** Sends a turn of a stored conversation: earlier messages are added, and this turn is saved. */
    String complete(String systemPrompt, String userMessage, String conversationId);
}
