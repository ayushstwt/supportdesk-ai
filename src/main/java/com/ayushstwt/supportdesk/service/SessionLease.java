package com.ayushstwt.supportdesk.service;

import java.util.UUID;

/** The right to process one message of a session. */
public record SessionLease(Long sessionId, UUID conversationId, UUID token) {
}
