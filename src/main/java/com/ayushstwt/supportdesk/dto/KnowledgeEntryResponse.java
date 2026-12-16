package com.ayushstwt.supportdesk.dto;

import com.ayushstwt.supportdesk.entity.KnowledgeEntry;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

public record KnowledgeEntryResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "1") Long tenantId,
        @Schema(example = "Opening hours") String title,
        @Schema(example = "We are open Monday to Friday, 9am to 6pm.") String content,
        @Schema(example = "general") String category,
        @Schema(example = "10") int priority,
        @Schema(example = "15") int tokenEstimate,
        @Schema(example = "2026-12-16T10:15:30Z") Instant createdOn,
        @Schema(example = "2026-12-16T10:15:30Z") Instant updatedOn
) {

    public static KnowledgeEntryResponse from(Long tenantId, KnowledgeEntry entry) {
        return new KnowledgeEntryResponse(entry.getId(), tenantId, entry.getTitle(), entry.getContent(),
                entry.getCategory(), entry.getPriority(), entry.getTokenEstimate(), entry.getCreatedOn(),
                entry.getUpdatedOn());
    }
}
