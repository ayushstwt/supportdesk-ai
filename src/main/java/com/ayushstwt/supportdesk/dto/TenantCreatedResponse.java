package com.ayushstwt.supportdesk.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/** A new tenant together with its first API key. */
public record TenantCreatedResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "Acme Stores") String name,
        @Schema(example = "acme-stores") String slug,
        @Schema(example = "FREE") String plan,
        Instant createdOn,
        Instant updatedOn,
        ApiKeyCreatedResponse apiKey
) {

    public static TenantCreatedResponse from(TenantResponse tenant, ApiKeyCreatedResponse apiKey) {
        return new TenantCreatedResponse(tenant.id(), tenant.name(), tenant.slug(), tenant.plan(),
                tenant.createdOn(), tenant.updatedOn(), apiKey);
    }
}
