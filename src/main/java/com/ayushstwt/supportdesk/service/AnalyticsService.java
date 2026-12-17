package com.ayushstwt.supportdesk.service;

import com.ayushstwt.supportdesk.config.AnalyticsProperties;
import com.ayushstwt.supportdesk.dto.AnalyticsDailyResponse;
import com.ayushstwt.supportdesk.dto.AnalyticsSummaryResponse;
import com.ayushstwt.supportdesk.exception.InvalidRequestException;
import com.ayushstwt.supportdesk.repository.AuditLogRepository;
import com.ayushstwt.supportdesk.repository.ChatSessionRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Figures about a tenant's chat calls, aggregated by the database. Days are UTC. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AnalyticsService {

    private static final int DEFAULT_RANGE_DAYS = 7;

    private final AuditLogRepository auditRepository;
    private final ChatSessionRepository sessionRepository;
    private final TenantService tenantService;
    private final AnalyticsProperties properties;
    private final Clock clock;

    /** Both days are included. */
    private record Range(LocalDate first, LocalDate last) {

        Instant start() {
            return first.atStartOfDay(ZoneOffset.UTC).toInstant();
        }

        Instant end() {
            return last.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        }
    }

    public AnalyticsSummaryResponse summary(Long tenantId, LocalDate from, LocalDate to) {
        Range range = range(from, to);
        tenantService.require(tenantId);
        return AnalyticsSummaryResponse.from(range.first(), range.last(),
                auditRepository.summarize(tenantId, range.start(), range.end()),
                sessionRepository.countCreatedBetween(tenantId, range.start(), range.end()));
    }

    public List<AnalyticsDailyResponse> daily(Long tenantId, LocalDate from, LocalDate to) {
        Range range = range(from, to);
        tenantService.require(tenantId);
        return auditRepository.summarizeByDay(tenantId, range.first(), range.last(), range.start(), range.end())
                .stream().map(AnalyticsDailyResponse::from).toList();
    }

    private Range range(LocalDate from, LocalDate to) {
        LocalDate today = LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC);
        LocalDate last = to != null ? to : today;
        requireCommonEra("to", last);
        int defaultDays = Math.min(DEFAULT_RANGE_DAYS, properties.maxRangeDays());
        LocalDate first = from != null ? from : last.minusDays(defaultDays - 1L);
        requireCommonEra("from", first);
        if (first.isAfter(today)) {
            throw new InvalidRequestException("from", "must not be in the future");
        }
        if (first.isAfter(last)) {
            throw new InvalidRequestException("from", "must not be after to");
        }
        if (ChronoUnit.DAYS.between(first, last) >= properties.maxRangeDays()) {
            throw new InvalidRequestException("to",
                    "range must not be longer than " + properties.maxRangeDays() + " days");
        }
        return new Range(first, last);
    }

    // Java accepts years that Postgres cannot store
    private static void requireCommonEra(String field, LocalDate date) {
        if (date.getYear() < 1) {
            throw new InvalidRequestException(field, "must be in year 1 or later");
        }
    }
}
