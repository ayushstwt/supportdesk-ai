package com.ayushstwt.supportdesk.repository;

/** The row of {@link AuditLogRepository#summarize}. The Double values are null without matching calls. */
public interface AuditSummary {

    long getTotalRequests();

    long getSuccessCount();

    long getBlockedByGuardrailCount();

    long getRateLimitedCount();

    long getProviderErrorCount();

    long getClientCancelledCount();

    Double getSuccessRate();

    long getPromptTokens();

    long getCompletionTokens();

    Double getAverageLatencyMs();

    Double getP95LatencyMs();

    long getPiiMaskedTotal();
}
