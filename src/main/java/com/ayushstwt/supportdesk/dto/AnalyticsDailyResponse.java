package com.ayushstwt.supportdesk.dto;

import com.ayushstwt.supportdesk.repository.DailyActivity;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;

public record AnalyticsDailyResponse(
        @Schema(example = "2026-12-16", description = "UTC date") LocalDate date,
        @Schema(example = "8") long requests,
        @Schema(example = "7") long successCount,
        @Schema(example = "4460") long totalTokens,
        @Schema(example = "790.1", description = "Successful calls only; null without any") Double averageLatencyMs,
        @Schema(description = "The day's usage record; null without one") Usage usage
) {

    @Schema(name = "AnalyticsDailyUsage")
    public record Usage(
            @Schema(example = "7") long requestCount,
            @Schema(example = "3640") long promptTokens,
            @Schema(example = "820") long completionTokens,
            @Schema(example = "4460") long totalTokens
    ) {
    }

    public static AnalyticsDailyResponse from(DailyActivity day) {
        Usage usage = day.getUsageRequestCount() == null ? null : new Usage(day.getUsageRequestCount(),
                day.getUsagePromptTokens(), day.getUsageCompletionTokens(), day.getUsageTotalTokens());
        return new AnalyticsDailyResponse(day.getDay(), day.getRequests(), day.getSuccessCount(),
                day.getTotalTokens(), day.getAverageLatencyMs(), usage);
    }
}
