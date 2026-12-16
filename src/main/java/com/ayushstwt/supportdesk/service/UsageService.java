package com.ayushstwt.supportdesk.service;

import com.ayushstwt.supportdesk.config.UsageProperties;
import com.ayushstwt.supportdesk.dto.UsageTodayResponse;
import com.ayushstwt.supportdesk.entity.UsageRecord;
import com.ayushstwt.supportdesk.exception.UsageLimitException;
import com.ayushstwt.supportdesk.repository.UsageRecordRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Daily token accounting per tenant. Days are UTC. */
@Service
@RequiredArgsConstructor
public class UsageService {

    private final UsageRecordRepository repository;
    private final TenantService tenantService;
    private final UsageProperties properties;
    private final Clock clock;

    /**
     * A check, not a reservation: calls running at the same time all pass it, so the limit can be
     * exceeded by everything that was in flight when it was reached.
     */
    public void requireWithinLimit(Long tenantId) {
        long limit = properties.dailyTokenLimit(tenantService.require(tenantId).getPlan());
        if (limit == UsageProperties.UNLIMITED) {
            return;
        }
        long used = find(tenantId, today()).map(UsageRecord::getTotalTokens).orElse(0L);
        if (used >= limit) {
            throw new UsageLimitException(secondsUntilTomorrow());
        }
    }

    public void record(Long tenantId, int promptTokens, int completionTokens) {
        repository.add(tenantId, today(), promptTokens, completionTokens,
                (long) promptTokens + completionTokens, clock.instant().truncatedTo(ChronoUnit.MICROS));
    }

    public UsageTodayResponse today(Long tenantId) {
        long limit = properties.dailyTokenLimit(tenantService.require(tenantId).getPlan());
        LocalDate date = today();
        Optional<UsageRecord> usage = find(tenantId, date);
        long used = usage.map(UsageRecord::getTotalTokens).orElse(0L);
        boolean unlimited = limit == UsageProperties.UNLIMITED;
        return new UsageTodayResponse(date, used, unlimited ? null : limit,
                unlimited ? null : Math.max(0, limit - used),
                usage.map(UsageRecord::getRequestCount).orElse(0L));
    }

    public int purgeExpired() {
        return repository.purgeBefore(today().minusDays(properties.retention().toDays()));
    }

    private Optional<UsageRecord> find(Long tenantId, LocalDate date) {
        return repository.findByTenantIdAndUsageDate(tenantId, date);
    }

    private LocalDate today() {
        return LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC);
    }

    // Rounded up, so that a client that waits this long lands in the new day
    private long secondsUntilTomorrow() {
        Instant tomorrow = today().plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        return Math.ceilDiv(Duration.between(clock.instant(), tomorrow).toMillis(), 1000L);
    }
}
