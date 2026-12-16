package com.ayushstwt.supportdesk.dto;

import com.ayushstwt.supportdesk.entity.Tenant;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

public record TenantResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "Acme Stores") String name,
        @Schema(example = "acme-stores") String slug,
        @Schema(example = "FREE") String plan,
        @Schema(example = "2026-12-16T10:15:30Z") Instant createdOn,
        @Schema(example = "2026-12-16T10:15:30Z") Instant updatedOn
) {

    public static TenantResponse from(Tenant tenant) {
        return new TenantResponse(tenant.getId(), tenant.getName(), tenant.getSlug(), tenant.getPlan(),
                tenant.getCreatedOn(), tenant.getUpdatedOn());
    }
}
