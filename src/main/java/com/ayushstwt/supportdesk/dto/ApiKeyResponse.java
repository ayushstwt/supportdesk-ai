package com.ayushstwt.supportdesk.dto;

import com.ayushstwt.supportdesk.entity.TenantApiKey;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

public record ApiKeyResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "Ab3dE9fG") String prefix,
        @Schema(example = "backend server") String label,
        Instant createdOn,
        @Schema(description = "Accurate to about a minute") Instant lastUsedAt,
        Instant expiresAt,
        @Schema(example = "false") boolean revoked
) {

    public static ApiKeyResponse from(TenantApiKey apiKey) {
        return new ApiKeyResponse(apiKey.getId(), apiKey.getKeyPrefix(), apiKey.getLabel(), apiKey.getCreatedOn(),
                apiKey.getLastUsedAt(), apiKey.getExpiresAt(), apiKey.getRevokedAt() != null);
    }
}
