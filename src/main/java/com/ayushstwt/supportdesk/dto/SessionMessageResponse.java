package com.ayushstwt.supportdesk.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

public record SessionMessageResponse(
        @Schema(example = "USER", allowableValues = {"USER", "ASSISTANT"}) String role,
        @Schema(example = "What are your opening hours?") String content,
        @Schema(example = "2026-12-16T10:15:30Z") Instant timestamp
) {

    // Frameworks log objects at debug level, and messages must not be logged
    @Override
    public String toString() {
        return "SessionMessageResponse[hidden]";
    }
}
