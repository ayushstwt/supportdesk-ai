package com.ayushstwt.supportdesk.dto;

import com.ayushstwt.supportdesk.entity.TenantApiKey;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/** The only response that ever carries a key. */
public record ApiKeyCreatedResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "sd_Ab3dE9fG_<secret>", description = "Shown once. Store it now") String key,
        @Schema(example = "Ab3dE9fG") String prefix,
        @Schema(example = "backend server") String label,
        Instant createdOn,
        Instant expiresAt
) {

    public static ApiKeyCreatedResponse from(TenantApiKey apiKey, String key) {
        return new ApiKeyCreatedResponse(apiKey.getId(), key, apiKey.getKeyPrefix(), apiKey.getLabel(),
                apiKey.getCreatedOn(), apiKey.getExpiresAt());
    }

    // Keeps the key out of anything that prints this object
    @Override
    public String toString() {
        return "ApiKeyCreatedResponse[id=" + id + ", prefix=" + prefix + "]";
    }
}
