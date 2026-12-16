package com.ayushstwt.supportdesk.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;

public record UsageTodayResponse(
        @Schema(example = "2026-12-16", description = "UTC date") LocalDate date,
        @Schema(example = "1520") long tokensUsed,
        @Schema(example = "20000", description = "null when the plan is unlimited") Long limit,
        @Schema(example = "18480", description = "null when the plan is unlimited") Long remaining,
        @Schema(example = "4") long requestCount
) {
}
