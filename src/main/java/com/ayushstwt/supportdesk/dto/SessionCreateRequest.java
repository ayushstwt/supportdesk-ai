package com.ayushstwt.supportdesk.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SessionCreateRequest(
        @Schema(example = "customer-1042")
        @NotBlank @Size(max = 200) String customerRef
) {
}
