package com.ayushstwt.supportdesk.config;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * @param maxDuration       longest time one streamed reply may take; must be shorter than the message lease
 * @param keepAliveInterval pause between comments that keep the connection open and reveal a client that left
 */
@Validated
@ConfigurationProperties("supportdesk.stream")
public record StreamProperties(
        @DefaultValue("90s") @NotNull Duration maxDuration,
        @DefaultValue("10s") @NotNull Duration keepAliveInterval
) {

    @AssertTrue(message = "stream durations must be positive")
    public boolean isDurationsPositive() {
        return maxDuration.isPositive() && keepAliveInterval.isPositive();
    }
}
