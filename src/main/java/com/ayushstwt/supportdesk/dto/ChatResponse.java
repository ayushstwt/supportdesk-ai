package com.ayushstwt.supportdesk.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record ChatResponse(
        @Schema(example = "We are open Monday to Friday, 9am to 6pm.") String reply
) {
}
