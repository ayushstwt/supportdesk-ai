package com.ayushstwt.supportdesk.dto;

import com.ayushstwt.supportdesk.repository.AuditSummary;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;

public record AnalyticsSummaryResponse(
        @Schema(example = "2026-12-10", description = "First UTC day covered") LocalDate from,
        @Schema(example = "2026-12-16", description = "Last UTC day covered") LocalDate to,
        @Schema(example = "40") long totalRequests,
        @Schema(example = "34") long successCount,
        @Schema(example = "3") long blockedByGuardrailCount,
        @Schema(example = "1", description = "Refused by the plan's daily limit") long rateLimitedCount,
        @Schema(example = "2", description = "Includes rate limiting by the provider") long providerErrorCount,
        @Schema(example = "0", description = "The client left during a streamed reply") long clientCancelledCount,
        @Schema(example = "0.85", description = "0 to 1; null without requests") Double successRate,
        @Schema(example = "18200") long promptTokens,
        @Schema(example = "4100") long completionTokens,
        @Schema(example = "22300") long totalTokens,
        @Schema(example = "812.4", description = "Successful calls only; null without any") Double averageLatencyMs,
        @Schema(example = "1630.5", description = "Successful calls only; null without any") Double p95LatencyMs,
        @Schema(example = "5") long piiMaskedTotal,
        @Schema(example = "12") long sessionsStarted
) {

    public static AnalyticsSummaryResponse from(LocalDate from, LocalDate to, AuditSummary audit,
                                                long sessionsStarted) {
        return new AnalyticsSummaryResponse(from, to, audit.getTotalRequests(), audit.getSuccessCount(),
                audit.getBlockedByGuardrailCount(), audit.getRateLimitedCount(), audit.getProviderErrorCount(),
                audit.getClientCancelledCount(), audit.getSuccessRate(), audit.getPromptTokens(),
                audit.getCompletionTokens(), audit.getPromptTokens() + audit.getCompletionTokens(),
                audit.getAverageLatencyMs(), audit.getP95LatencyMs(), audit.getPiiMaskedTotal(), sessionsStarted);
    }
}
