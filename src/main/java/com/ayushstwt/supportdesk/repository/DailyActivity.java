package com.ayushstwt.supportdesk.repository;

import java.time.LocalDate;

/** One UTC day of {@link AuditLogRepository#summarizeByDay}. The usage values are null without a usage record. */
public interface DailyActivity {

    LocalDate getDay();

    long getRequests();

    long getSuccessCount();

    long getTotalTokens();

    Double getAverageLatencyMs();

    Long getUsageRequestCount();

    Long getUsagePromptTokens();

    Long getUsageCompletionTokens();

    Long getUsageTotalTokens();
}
