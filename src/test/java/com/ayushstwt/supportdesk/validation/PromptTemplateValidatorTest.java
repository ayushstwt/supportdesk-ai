package com.ayushstwt.supportdesk.validation;

import static org.assertj.core.api.Assertions.assertThat;

import com.ayushstwt.supportdesk.service.PromptService;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class PromptTemplateValidatorTest {

    private final PromptTemplateValidator validator = new PromptTemplateValidator();

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {PromptService.DEFAULT_TEMPLATE, "No variables", "{tone} {tone}", "A {knowledge} B"})
    void acceptsKnownVariables(String template) {
        assertThat(validator.isValid(template, null)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Hello {", "Hello {name}", "{tone.length}", "{ tone }", "{{tone}}", "{knowledge} {knowledge}"})
    void rejectsStrayBracesAndUnknownVariables(String template) {
        assertThat(validator.isValid(template, null)).isFalse();
    }
}
