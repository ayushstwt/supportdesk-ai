package com.ayushstwt.supportdesk.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.ayushstwt.supportdesk.config.UsageProperties;
import com.ayushstwt.supportdesk.entity.Tenant;
import com.ayushstwt.supportdesk.entity.UsageRecord;
import com.ayushstwt.supportdesk.exception.UsageLimitException;
import com.ayushstwt.supportdesk.repository.UsageRecordRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class UsageServiceTest {

    private final UsageRecordRepository repository = mock(UsageRecordRepository.class);
    private final TenantService tenants = mock(TenantService.class);
    // Half a second more than 90 seconds before midnight
    private final UsageService service = new UsageService(repository, tenants,
            new UsageProperties(Map.of("FREE", new UsageProperties.Plan(100)), Duration.ofDays(400)),
            Clock.fixed(Instant.parse("2026-12-16T23:58:29.500Z"), ZoneOffset.UTC));

    @Test
    void asksToRetryAfterUtcMidnight() {
        usage("something-else", 100);

        assertThatThrownBy(() -> service.requireWithinLimit(1L))
                .isInstanceOfSatisfying(UsageLimitException.class,
                        e -> assertThat(e.getRetryAfterSeconds()).isEqualTo(91));
    }

    @Test
    void allowsACallBelowTheLimit() {
        usage("free", 99);

        service.requireWithinLimit(1L);

        assertThat(service.today(1L).remaining()).isEqualTo(1);
    }

    private void usage(String plan, long totalTokens) {
        Tenant tenant = new Tenant();
        tenant.setPlan(plan);
        when(tenants.require(1L)).thenReturn(tenant);
        UsageRecord record = new UsageRecord();
        record.setTotalTokens(totalTokens);
        when(repository.findByTenantIdAndUsageDate(1L, LocalDate.parse("2026-12-16")))
                .thenReturn(Optional.of(record));
    }
}
