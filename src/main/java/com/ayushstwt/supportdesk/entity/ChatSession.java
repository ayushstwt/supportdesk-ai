package com.ayushstwt.supportdesk.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.SQLRestriction;

@Getter
@Setter
@Entity
@Table(name = "chat_session")
@SQLRestriction("is_deleted = false")
public class ChatSession extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false, updatable = false)
    private Tenant tenant;

    @Column(name = "customer_ref", nullable = false, length = 200)
    private String customerRef;

    /** Public identifier of the session, and the key of its conversation memory. */
    @Column(name = "conversation_id", nullable = false, unique = true, updatable = false)
    private UUID conversationId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SessionStatus status;

    @Column(name = "last_activity_at", nullable = false)
    private Instant lastActivityAt;

    /** When the session stopped being active, by closing or expiring. */
    @Column(name = "closed_at")
    private Instant closedAt;

    /** Identifies the request currently processing a message. */
    @Column(name = "lease_token")
    private UUID leaseToken;

    @Column(name = "lease_until")
    private Instant leaseUntil;
}
