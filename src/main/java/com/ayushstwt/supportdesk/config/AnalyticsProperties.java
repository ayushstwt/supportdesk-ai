package com.ayushstwt.supportdesk.config;

import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * @param maxRangeDays most days one analytics request may cover
 */
@Validated
@ConfigurationProperties("supportdesk.analytics")
public record AnalyticsProperties(@DefaultValue("90") @Min(1) int maxRangeDays) {
}
