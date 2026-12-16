package com.ayushstwt.supportdesk.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("supportdesk.pii")
public record PiiProperties(
        @DefaultValue("true") boolean enabled,
        @DefaultValue("true") boolean email,
        @DefaultValue("true") boolean phone,
        @DefaultValue("true") boolean card,
        @DefaultValue("true") boolean aadhaar,
        @DefaultValue("true") boolean pan
) {
}
