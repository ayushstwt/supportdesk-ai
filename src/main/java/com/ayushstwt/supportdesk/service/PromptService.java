package com.ayushstwt.supportdesk.service;

import com.ayushstwt.supportdesk.entity.PromptConfig;
import com.ayushstwt.supportdesk.entity.Tenant;
import com.ayushstwt.supportdesk.repository.PromptConfigRepository;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class PromptService {

    public static final String DEFAULT_TONE = "professional and friendly";
    public static final String DEFAULT_LANGUAGE = "English";
    public static final String DEFAULT_TEMPLATE = """
            You are the customer support assistant for {businessName}.
            Use a {tone} tone and reply in {language}.
            If you do not know the answer, say so instead of guessing.
            Rules you must follow:
            {rules}
            """;

    private static final String NO_RULES = "No additional rules.";

    private final TenantService tenantService;
    private final PromptConfigRepository promptConfigRepository;

    @Transactional(readOnly = true)
    public String buildSystemPrompt(Long tenantId) {
        Tenant tenant = tenantService.require(tenantId);
        PromptConfig config = promptConfigRepository.findByTenantId(tenantId).orElse(null);
        String template = config == null || !StringUtils.hasText(config.getSystemTemplate())
                ? DEFAULT_TEMPLATE : config.getSystemTemplate();
        Map<String, Object> variables = Map.of(
                "businessName", tenant.getName(),
                "tone", config == null ? DEFAULT_TONE : config.getTone(),
                "language", config == null ? DEFAULT_LANGUAGE : config.getLanguage(),
                "rules", config == null || !StringUtils.hasText(config.getRules()) ? NO_RULES : config.getRules());
        return PromptTemplate.builder().template(template).build().render(variables);
    }
}
