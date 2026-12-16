package com.ayushstwt.supportdesk.dto;

import com.ayushstwt.supportdesk.entity.ChatSession;
import com.ayushstwt.supportdesk.entity.SessionStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

public record SessionResponse(
        @Schema(example = "3f2b8c1e-5d7a-4a57-9a55-0c6a9a1b2c3d") UUID sessionId,
        @Schema(example = "1") Long tenantId,
        @Schema(example = "customer-1042") String customerRef,
        @Schema(example = "ACTIVE") SessionStatus status,
        @Schema(example = "2026-12-16T10:15:30Z") Instant lastActivityAt,
        @Schema(example = "null") Instant closedAt,
        @Schema(example = "2026-12-16T10:15:30Z") Instant createdOn
) {

    public static SessionResponse from(Long tenantId, ChatSession session) {
        return new SessionResponse(session.getConversationId(), tenantId, session.getCustomerRef(),
                session.getStatus(), session.getLastActivityAt(), session.getClosedAt(), session.getCreatedOn());
    }
}
