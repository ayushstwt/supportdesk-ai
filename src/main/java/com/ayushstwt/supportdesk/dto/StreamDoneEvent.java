package com.ayushstwt.supportdesk.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** Data of the "done" event that ends a complete reply. */
public record StreamDoneEvent(
        @Schema(example = "3") int knowledgeEntriesUsed,
        @Schema(example = "120") int knowledgeTokensEstimated,
        @Schema(example = "false", description = "true when some entries did not fit the token budget")
        boolean knowledgeTruncated,
        @Schema(example = "245") int promptTokens,
        @Schema(example = "46") int completionTokens,
        @Schema(example = "false", description = "true when the provider sent no token counts")
        boolean tokensEstimated
) {
}
