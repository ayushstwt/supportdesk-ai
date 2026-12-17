package com.ayushstwt.supportdesk.repository;

import com.ayushstwt.supportdesk.entity.AuditLog;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

/** Native queries bypass the soft delete filter of the entity, so the aggregates state it themselves. */
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    /**
     * The UTC day of created_on. Seconds since 1970 do not depend on the time zone of the database
     * session, for a timestamptz as well as for a timestamp that holds UTC.
     */
    String UTC_DAY = "date '1970-01-01' + cast(floor(extract(epoch from created_on) / 86400) as integer)";

    @Transactional
    @Modifying
    @Query(nativeQuery = true, value = "delete from audit_log where created_on < :before")
    int purgeBefore(@Param("before") Instant before);

    /** Always returns one row. Latencies cover successful calls only. */
    @Query(nativeQuery = true, value = """
            select count(*) as total_requests,
                   count(*) filter (where outcome = 'SUCCESS') as success_count,
                   count(*) filter (where outcome = 'BLOCKED_GUARDRAIL') as blocked_by_guardrail_count,
                   count(*) filter (where outcome = 'RATE_LIMITED') as rate_limited_count,
                   count(*) filter (where outcome = 'PROVIDER_ERROR') as provider_error_count,
                   count(*) filter (where outcome = 'CLIENT_CANCELLED') as client_cancelled_count,
                   round(cast(count(*) filter (where outcome = 'SUCCESS') as numeric) / nullif(count(*), 0), 4)
                       as success_rate,
                   coalesce(sum(prompt_tokens), 0) as prompt_tokens,
                   coalesce(sum(completion_tokens), 0) as completion_tokens,
                   round(avg(latency_ms) filter (where outcome = 'SUCCESS'), 1) as average_latency_ms,
                   round(cast(percentile_cont(0.95) within group (order by latency_ms)
                       filter (where outcome = 'SUCCESS') as numeric), 1) as p95_latency_ms,
                   coalesce(sum(pii_masked_count), 0) as pii_masked_total
            from audit_log
            where tenant_id = :tenantId and is_deleted = false
              and created_on >= :start and created_on < :end
            """)
    AuditSummary summarize(@Param("tenantId") Long tenantId, @Param("start") Instant start,
                           @Param("end") Instant end);

    /** One row for every day from first to last. start and end are the same range as instants. */
    @Query(nativeQuery = true, value = """
            select days.day as day,
                   coalesce(activity.requests, 0) as requests,
                   coalesce(activity.success_count, 0) as success_count,
                   coalesce(activity.total_tokens, 0) as total_tokens,
                   activity.average_latency_ms as average_latency_ms,
                   daily_usage.request_count as usage_request_count,
                   daily_usage.prompt_tokens as usage_prompt_tokens,
                   daily_usage.completion_tokens as usage_completion_tokens,
                   daily_usage.total_tokens as usage_total_tokens
            from (select cast(:first as date) + n as day
                  from generate_series(0, cast(:last as date) - cast(:first as date)) as n) days
            left join (select count(*) as requests,
                              count(*) filter (where outcome = 'SUCCESS') as success_count,
                              sum(prompt_tokens) + sum(completion_tokens) as total_tokens,
                              round(avg(latency_ms) filter (where outcome = 'SUCCESS'), 1) as average_latency_ms,
            """ + UTC_DAY + """
             as day
                       from audit_log
                       where tenant_id = :tenantId and is_deleted = false
                         and created_on >= :start and created_on < :end
                       group by 5) activity on activity.day = days.day
            left join usage_record daily_usage on daily_usage.tenant_id = :tenantId
                                              and daily_usage.usage_date = days.day
                                              and daily_usage.is_deleted = false
            order by days.day
            """)
    List<DailyActivity> summarizeByDay(@Param("tenantId") Long tenantId, @Param("first") LocalDate first,
                                       @Param("last") LocalDate last, @Param("start") Instant start,
                                       @Param("end") Instant end);
}
