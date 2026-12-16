package com.ayushstwt.supportdesk.ai;

import com.ayushstwt.supportdesk.advisor.AiCall;
import com.ayushstwt.supportdesk.advisor.AuditAdvisor;
import com.ayushstwt.supportdesk.advisor.GuardrailAdvisor;
import com.ayushstwt.supportdesk.advisor.PiiMaskingAdvisor;
import com.ayushstwt.supportdesk.advisor.PromptSizeAdvisor;
import com.ayushstwt.supportdesk.advisor.UsageAdvisor;
import com.ayushstwt.supportdesk.config.SessionProperties;
import java.util.List;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.session.EventFilter;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.advisor.SessionMemoryAdvisor;
import org.springframework.stereotype.Component;

@Component
public class SpringAiLlmClient implements LlmClient {

    private final ChatClient chatClient;
    // Applied to every call. Their order comes from each advisor, not from this list
    private final List<Advisor> governance;
    // Not a bean: it must apply only to calls that belong to a session
    private final SessionMemoryAdvisor memoryAdvisor;

    public SpringAiLlmClient(ChatClient chatClient, SessionService sessionService, SessionProperties properties,
            AuditAdvisor audit, GuardrailAdvisor guardrail, PiiMaskingAdvisor piiMasking, UsageAdvisor usage,
            PromptSizeAdvisor promptSize) {
        this.chatClient = chatClient;
        this.governance = List.of(audit, guardrail, piiMasking, usage, promptSize);
        this.memoryAdvisor = SessionMemoryAdvisor.builder(sessionService)
                .eventFilter(EventFilter.lastN(properties.memoryWindowMessages()))
                .build();
    }

    @Override
    public String complete(AiCall call, String systemPrompt, String userMessage) {
        return prompt(call)
                .system(systemPrompt)
                .user(userMessage)
                .call()
                .content();
    }

    @Override
    public String complete(AiCall call, String systemPrompt, String userMessage, String conversationId) {
        return prompt(call)
                .advisors(advisor -> advisor.advisors(memoryAdvisor)
                        .param(ChatMemory.CONVERSATION_ID, conversationId))
                .system(systemPrompt)
                .user(userMessage)
                .call()
                .content();
    }

    private ChatClient.ChatClientRequestSpec prompt(AiCall call) {
        return chatClient.prompt()
                .advisors(advisor -> advisor.advisors(governance).param(AiCall.CONTEXT_KEY, call));
    }
}
