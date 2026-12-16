package com.ayushstwt.supportdesk.service;

import com.ayushstwt.supportdesk.dto.SessionMessageResponse;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Direct access to the Spring AI session tables, for what the library does not offer: paging the
 * history, undoing a failed turn and removing old conversations. The library stores UTC timestamps.
 */
@Repository
@RequiredArgsConstructor
public class ConversationStore {

    private static final String VISIBLE_MESSAGES = """
             from ai_session_event
             where session_id = ? and event_type = 'MESSAGE' and message_type in ('USER', 'ASSISTANT')
               and synthetic = false""";

    private final JdbcTemplate jdbcTemplate;

    public Page<SessionMessageResponse> history(UUID conversationId, Pageable pageable) {
        String id = conversationId.toString();
        Long total = jdbcTemplate.queryForObject("select count(*)" + VISIBLE_MESSAGES, Long.class, id);
        List<SessionMessageResponse> messages = jdbcTemplate.query(
                "select message_type, message_content, \"timestamp\"" + VISIBLE_MESSAGES
                        + " order by seq limit ? offset ?",
                (row, number) -> new SessionMessageResponse(row.getString("message_type"),
                        row.getString("message_content"),
                        row.getObject("timestamp", LocalDateTime.class).toInstant(ZoneOffset.UTC)),
                id, pageable.getPageSize(), pageable.getOffset());
        return new PageImpl<>(messages, pageable, total == null ? 0 : total);
    }

    /** Position of the newest stored event, or 0 when there is none. */
    public long lastSequence(UUID conversationId) {
        Long sequence = jdbcTemplate.queryForObject(
                "select coalesce(max(seq), 0) from ai_session_event where session_id = ?",
                Long.class, conversationId.toString());
        return sequence == null ? 0 : sequence;
    }

    public void deleteEventsAfter(UUID conversationId, long sequence) {
        jdbcTemplate.update("delete from ai_session_event where session_id = ? and seq > ?",
                conversationId.toString(), sequence);
    }

    /** Ended sessions past the retention period that still have stored messages. */
    public List<UUID> findPurgeable(Instant endedBefore, Instant now, int limit) {
        return jdbcTemplate.queryForList("""
                select c.conversation_id from chat_session c
                where c.status <> 'ACTIVE' and c.closed_at < ?
                  and (c.lease_until is null or c.lease_until < ?)
                  and exists (select 1 from ai_session a where a.id = cast(c.conversation_id as varchar))
                limit ?""", UUID.class, utc(endedBefore), utc(now), limit);
    }

    @Transactional
    public void delete(UUID conversationId) {
        String id = conversationId.toString();
        jdbcTemplate.update("delete from ai_session_event where session_id = ?", id);
        jdbcTemplate.update("delete from ai_session_index where session_id = ?", id);
        jdbcTemplate.update("delete from ai_session where id = ?", id);
    }

    private static OffsetDateTime utc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
