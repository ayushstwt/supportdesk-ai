package com.ayushstwt.supportdesk.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record KnowledgePreviewResponse(
        @Schema(example = "### Opening hours\nWe are open Monday to Friday, 9am to 6pm.") String context,
        @Schema(example = "15") int totalTokens,
        @Schema(example = "[\"Opening hours\"]") List<String> entriesUsed,
        @Schema(example = "[\"Long returns policy\"]") List<String> entriesDropped
) {
}
