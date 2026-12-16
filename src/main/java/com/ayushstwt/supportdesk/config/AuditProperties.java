package com.ayushstwt.supportdesk.config;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.time.temporal.ChronoUnit;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.boot.convert.DurationUnit;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("supportdesk.audit")
public record AuditProperties(
        @DefaultValue("90") @DurationUnit(ChronoUnit.DAYS) @NotNull Duration retention
) {

    @AssertTrue(message = "retention must be at least one day")
    public boolean isRetentionPositive() {
        return retention.toDays() >= 1;
    }
}
