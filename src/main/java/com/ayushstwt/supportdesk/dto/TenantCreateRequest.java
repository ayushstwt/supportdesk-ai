package com.ayushstwt.supportdesk.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record TenantCreateRequest(
        @Schema(example = "Acme Stores")
        @NotBlank @Size(max = 150) String name,

        @Schema(example = "acme-stores")
        @NotBlank @Size(max = 100)
        @Pattern(regexp = "^[a-z0-9]+(-[a-z0-9]+)*$", message = "must contain lowercase letters, digits and single hyphens")
        String slug,

        @Schema(example = "FREE")
        @NotBlank @Size(max = 50) String plan
) {
}
