package com.ayushstwt.supportdesk.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record ChatResponse(
        @Schema(example = "We are open Monday to Friday, 9am to 6pm.") String reply,
        @Schema(example = "3") int knowledgeEntriesUsed,
        @Schema(example = "120") int knowledgeTokensEstimated,
        @Schema(example = "false", description = "true when some entries did not fit the token budget")
        boolean knowledgeTruncated
) {

    // Frameworks log objects at debug level, and messages must not be logged
    @Override
    public String toString() {
        return "ChatResponse[hidden]";
    }
}
