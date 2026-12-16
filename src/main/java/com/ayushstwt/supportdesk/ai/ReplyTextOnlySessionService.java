package com.ayushstwt.supportdesk.ai;

import java.time.Instant;
import java.util.List;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.session.CreateSessionRequest;
import org.springframework.ai.session.EventFilter;
import org.springframework.ai.session.Session;
import org.springframework.ai.session.SessionEvent;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.compaction.CompactionResult;
import org.springframework.ai.session.compaction.CompactionStrategy;
import org.springframework.ai.session.compaction.CompactionTrigger;

/**
 * Stores only the visible text of a reply. Reasoning models also return their reasoning, which can
 * quote the system prompt and knowledge, and which some providers reject when it is sent back.
 * Tool calls are dropped as well, so this has to change if tools are ever added.
 */
class ReplyTextOnlySessionService implements SessionService {

    private final SessionService delegate;

    ReplyTextOnlySessionService(SessionService delegate) {
        this.delegate = delegate;
    }

    private static SessionEvent textOnly(SessionEvent event) {
        if (!(event.getMessage() instanceof AssistantMessage reply)) {
            return event;
        }
        return SessionEvent.builder()
                .id(event.getId())
                .sessionId(event.getSessionId())
                .timestamp(event.getTimestamp())
                .message(new AssistantMessage(reply.getText()))
                .metadata(event.getMetadata())
                .build();
    }

    @Override
    public void appendEvent(SessionEvent event) {
        delegate.appendEvent(textOnly(event));
    }

    @Override
    public boolean appendEvents(String sessionId, List<SessionEvent> events, long expectedVersion) {
        return delegate.appendEvents(sessionId,
                events.stream().map(ReplyTextOnlySessionService::textOnly).toList(), expectedVersion);
    }

    @Override
    public Session create(CreateSessionRequest request) {
        return delegate.create(request);
    }

    @Override
    public Session findById(String sessionId) {
        return delegate.findById(sessionId);
    }

    @Override
    public List<Session> findByMetadata(String name, String value) {
        return delegate.findByMetadata(name, value);
    }

    @Override
    public void delete(String sessionId) {
        delegate.delete(sessionId);
    }

    @Override
    public int deleteExpiredSessions(Instant before) {
        return delegate.deleteExpiredSessions(before);
    }

    @Override
    public long getEventVersion(String sessionId) {
        return delegate.getEventVersion(sessionId);
    }

    @Override
    public List<SessionEvent> getEvents(String sessionId, EventFilter filter) {
        return delegate.getEvents(sessionId, filter);
    }

    @Override
    public CompactionResult compact(String sessionId, CompactionTrigger trigger, CompactionStrategy strategy) {
        return delegate.compact(sessionId, trigger, strategy);
    }
}
