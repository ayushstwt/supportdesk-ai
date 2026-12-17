package com.ayushstwt.supportdesk.config;

import java.time.Clock;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({GuardrailProperties.class, PiiProperties.class, UsageProperties.class,
        AuditProperties.class, AnalyticsProperties.class})
public class GovernanceConfig {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
