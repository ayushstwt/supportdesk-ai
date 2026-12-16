package com.ayushstwt.supportdesk.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public record ApiKeyCreateRequest(
        @Schema(example = "backend server") @NotBlank @Size(max = 100) String label,
        @Schema(example = "2027-12-31T00:00:00Z", description = "Optional; the key does not expire without it")
        @Future Instant expiresAt
) {
}
