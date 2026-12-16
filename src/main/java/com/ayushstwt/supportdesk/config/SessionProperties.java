package com.ayushstwt.supportdesk.config;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * @param idleTimeout          inactivity after which a session expires
 * @param memoryWindowMessages how many earlier messages are sent to the model
 * @param sweepInterval        pause between background sweeps
 * @param memoryRetention      how long messages of closed or expired sessions are kept
 * @param messageLease         longest time one message may hold its session
 */
@Validated
@ConfigurationProperties("supportdesk.session")
public record SessionProperties(
        @DefaultValue("30m") @NotNull Duration idleTimeout,
        @DefaultValue("10") @Min(1) @Max(200) int memoryWindowMessages,
        @DefaultValue("5m") @NotNull Duration sweepInterval,
        @DefaultValue("30d") @NotNull Duration memoryRetention,
        @DefaultValue("2m") @NotNull Duration messageLease
) {

    @AssertTrue(message = "session durations must be positive")
    public boolean isDurationsPositive() {
        return idleTimeout.isPositive() && sweepInterval.isPositive() && memoryRetention.isPositive()
                && messageLease.isPositive();
    }
}
