package com.ayushstwt.supportdesk.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.ayushstwt.supportdesk.entity.PromptConfig;
import com.ayushstwt.supportdesk.entity.Tenant;
import com.ayushstwt.supportdesk.repository.PromptConfigRepository;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PromptServiceTest {

    @Mock
    private TenantService tenantService;
    @Mock
    private PromptConfigRepository promptConfigRepository;
    @InjectMocks
    private PromptService promptService;

    @BeforeEach
    void setUp() {
        Tenant tenant = new Tenant();
        tenant.setName("Acme Stores");
        when(tenantService.require(1L)).thenReturn(tenant);
    }

    @Test
    void usesDefaultsWhenTenantHasNoConfig() {
        when(promptConfigRepository.findByTenantId(1L)).thenReturn(Optional.empty());

        String prompt = promptService.buildSystemPrompt(1L);

        assertThat(prompt)
                .contains("Acme Stores", PromptService.DEFAULT_TONE, PromptService.DEFAULT_LANGUAGE,
                        "No additional rules.")
                .doesNotContain("{");
    }

    @Test
    void rendersCustomTemplate() {
        when(promptConfigRepository.findByTenantId(1L))
                .thenReturn(Optional.of(config("{businessName}|{tone}|{language}|{rules}", "No refunds.")));

        assertThat(promptService.buildSystemPrompt(1L)).isEqualTo("Acme Stores|calm|Hindi|No refunds.");
    }

    @Test
    void keepsBracesThatComeFromValues() {
        when(promptConfigRepository.findByTenantId(1L))
                .thenReturn(Optional.of(config("{rules}", "Show codes as {CODE}")));

        assertThat(promptService.buildSystemPrompt(1L)).isEqualTo("Show codes as {CODE}");
    }

    @Test
    void usesDefaultTemplateWithTenantSettings() {
        when(promptConfigRepository.findByTenantId(1L)).thenReturn(Optional.of(config(null, null)));

        assertThat(promptService.buildSystemPrompt(1L)).contains("Use a calm tone and reply in Hindi.");
    }

    private static PromptConfig config(String template, String rules) {
        PromptConfig config = new PromptConfig();
        config.setTone("calm");
        config.setLanguage("Hindi");
        config.setSystemTemplate(template);
        config.setRules(rules);
        return config;
    }
}
