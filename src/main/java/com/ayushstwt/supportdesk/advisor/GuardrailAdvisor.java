package com.ayushstwt.supportdesk.advisor;

import com.ayushstwt.supportdesk.config.GuardrailProperties;
import com.ayushstwt.supportdesk.constants.ErrorMessages;
import com.ayushstwt.supportdesk.exception.ServiceException;
import java.text.Normalizer;
import java.util.List;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.stereotype.Component;

/** Rejects messages that look like prompt injection. A pattern list lowers the risk, it does not remove it. */
@Slf4j
@Component
public class GuardrailAdvisor implements CallAdvisor {

    private record Rule(String name, Pattern pattern) {
    }

    private final List<Rule> rules;

    public GuardrailAdvisor(GuardrailProperties properties) {
        // Compiled here, so that an invalid pattern stops the application at startup
        this.rules = !properties.enabled() ? List.of() : properties.blockPatterns().stream()
                .map(rule -> new Rule(rule.name(),
                        Pattern.compile(rule.pattern(), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE)))
                .toList();
    }

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
        String message = normalize(request.prompt().getUserMessage().getText());
        for (Rule rule : rules) {
            if (rule.pattern().matcher(message).find()) {
                // Neither the message nor the rule is revealed to the client
                log.warn("Guardrail rule '{}' blocked a message for tenant {}", rule.name(),
                        AiCall.of(request).getTenantId());
                throw new ServiceException(ErrorMessages.E007);
            }
        }
        return chain.nextCall(request);
    }

    // Removes invisible characters and uneven spacing that would hide a phrase from the patterns
    private static String normalize(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFKC)
                .replaceAll("\\p{Cf}", "")
                .replaceAll("(?U)\\s+", " ");
    }

    @Override
    public String getName() {
        return "guardrail";
    }

    @Override
    public int getOrder() {
        return AdvisorOrder.GUARDRAIL;
    }
}
