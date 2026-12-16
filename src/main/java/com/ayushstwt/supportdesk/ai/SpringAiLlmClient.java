package com.ayushstwt.supportdesk.ai;

import com.ayushstwt.supportdesk.config.SessionProperties;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.session.EventFilter;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.advisor.SessionMemoryAdvisor;
import org.springframework.stereotype.Component;

@Component
public class SpringAiLlmClient implements LlmClient {

    private final ChatClient chatClient;
    // Not a bean: it must apply only to calls that belong to a session
    private final SessionMemoryAdvisor memoryAdvisor;

    public SpringAiLlmClient(ChatClient chatClient, SessionService sessionService, SessionProperties properties) {
        this.chatClient = chatClient;
        this.memoryAdvisor = SessionMemoryAdvisor.builder(sessionService)
                .eventFilter(EventFilter.lastN(properties.memoryWindowMessages()))
                .build();
    }

    @Override
    public String complete(String systemPrompt, String userMessage) {
        return chatClient.prompt()
                .system(systemPrompt)
                .user(userMessage)
                .call()
                .content();
    }

    @Override
    public String complete(String systemPrompt, String userMessage, String conversationId) {
        return chatClient.prompt()
                .advisors(advisor -> advisor.advisors(memoryAdvisor)
                        .param(ChatMemory.CONVERSATION_ID, conversationId))
                .system(systemPrompt)
                .user(userMessage)
                .call()
                .content();
    }
}
