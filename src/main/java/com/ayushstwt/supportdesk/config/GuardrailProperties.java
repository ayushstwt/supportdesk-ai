package com.ayushstwt.supportdesk.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("supportdesk.guardrail")
public record GuardrailProperties(
        @DefaultValue("true") boolean enabled,
        @DefaultValue List<@Valid Rule> blockPatterns
) {

    /** The name identifies the rule in logs; the pattern is a case-insensitive regular expression. */
    public record Rule(@NotBlank String name, @NotBlank String pattern) {
    }
}
