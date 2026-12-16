package com.ayushstwt.supportdesk.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.boot.convert.DurationUnit;
import org.springframework.validation.annotation.Validated;

/**
 * @param plans     daily token limit per tenant plan
 * @param retention how long daily usage records are kept
 */
@Validated
@ConfigurationProperties("supportdesk.usage")
public record UsageProperties(
        @DefaultValue Map<String, @Valid Plan> plans,
        @DefaultValue("400") @DurationUnit(ChronoUnit.DAYS) @NotNull Duration retention
) {

    public static final long UNLIMITED = -1;
    /** Its limit also applies to tenants whose plan is not listed. */
    public static final String FALLBACK_PLAN = "FREE";

    public record Plan(@Min(UNLIMITED) long dailyTokenLimit) {
    }

    public long dailyTokenLimit(String plan) {
        Plan configured = plans.get(plan.toUpperCase(Locale.ROOT));
        return (configured != null ? configured : plans.get(FALLBACK_PLAN)).dailyTokenLimit();
    }

    @AssertTrue(message = "plans must contain FREE, and retention must be at least one day")
    public boolean isComplete() {
        return plans.containsKey(FALLBACK_PLAN) && retention.toDays() >= 1;
    }
}
