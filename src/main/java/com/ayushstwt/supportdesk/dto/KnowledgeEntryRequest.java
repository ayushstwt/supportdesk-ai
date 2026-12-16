package com.ayushstwt.supportdesk.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record KnowledgeEntryRequest(
        @Schema(example = "Opening hours")
        @NotBlank @Size(max = 200) String title,

        @Schema(example = "We are open Monday to Friday, 9am to 6pm.")
        @NotBlank @Size(max = 100000) String content,

        @Schema(example = "general")
        @NotBlank @Size(max = 100) String category,

        @Schema(example = "10", description = "Higher values are stuffed first. Defaults to 0.")
        Integer priority
) {
}
