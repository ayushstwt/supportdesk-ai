package com.ayushstwt.supportdesk.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.ayushstwt.supportdesk.config.AnalyticsProperties;
import com.ayushstwt.supportdesk.dto.ApiError;
import com.ayushstwt.supportdesk.exception.InvalidRequestException;
import com.ayushstwt.supportdesk.repository.AuditLogRepository;
import com.ayushstwt.supportdesk.repository.ChatSessionRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AnalyticsServiceTest {

    private final AuditLogRepository repository = mock(AuditLogRepository.class);
    // Already 17 December in Kolkata
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-16T20:00:00Z"), ZoneOffset.UTC);

    @ParameterizedTest
    @CsvSource({
            "90, , , 2026-12-10, 2026-12-16",
            "90, 2026-12-01, , 2026-12-01, 2026-12-16",
            "90, , 2026-11-20, 2026-11-14, 2026-11-20",
            "90, 2026-12-16, 2026-12-18, 2026-12-16, 2026-12-18",
            // The default range fits a smaller maximum
            "3, , , 2026-12-14, 2026-12-16"})
    void fillsInMissingDates(int maxDays, LocalDate from, LocalDate to, LocalDate first, LocalDate last) {
        service(maxDays).daily(1L, from, to);

        verify(repository).summarizeByDay(eq(1L), eq(first), eq(last),
                eq(Instant.parse(first + "T00:00:00Z")), eq(Instant.parse(last.plusDays(1) + "T00:00:00Z")));
    }

    @ParameterizedTest
    @CsvSource({
            "2026-12-17, 2026-12-18, from, must not be in the future",
            "2026-12-15, 2026-12-14, from, must not be after to",
            "2026-12-01, 2026-12-11, to, range must not be longer than 10 days"})
    void explainsWhatIsWrongWithARange(LocalDate from, LocalDate to, String field, String message) {
        assertThatThrownBy(() -> service(10).summary(1L, from, to))
                .asInstanceOf(InstanceOfAssertFactories.type(InvalidRequestException.class))
                .extracting(InvalidRequestException::getErrors, InstanceOfAssertFactories.LIST)
                .containsExactly(new ApiError(field, message));
    }

    @Test
    void acceptsExactlyTheMaximum() {
        service(10).daily(1L, LocalDate.parse("2026-12-01"), LocalDate.parse("2026-12-10"));

        verify(repository).summarizeByDay(any(), any(), any(), any(), any());
    }

    private AnalyticsService service(int maxDays) {
        return new AnalyticsService(repository, mock(ChatSessionRepository.class), mock(TenantService.class),
                new AnalyticsProperties(maxDays), clock);
    }
}
