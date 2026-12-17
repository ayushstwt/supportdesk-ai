package com.ayushstwt.supportdesk.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** Data of the "error" event that ends a reply which could not be completed. */
public record StreamErrorEvent(
        @Schema(example = "E008") String errorCode,
        @Schema(example = "AI provider is unavailable") String message
) {
}
