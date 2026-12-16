package com.ayushstwt.supportdesk.repository;

import com.ayushstwt.supportdesk.entity.UsageRecord;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface UsageRecordRepository extends JpaRepository<UsageRecord, Long> {

    Optional<UsageRecord> findByTenantIdAndUsageDate(Long tenantId, LocalDate usageDate);

    /** Adds one request to the tenant's day in a single statement, so concurrent calls cannot lose counts. */
    @Transactional
    @Modifying
    @Query(nativeQuery = true, value = """
            insert into usage_record (tenant_id, usage_date, prompt_tokens, completion_tokens, total_tokens,
                                      request_count, created_on, updated_on, is_active, is_deleted)
            values (:tenantId, :date, :prompt, :completion, :total, 1, :now, :now, true, false)
            on conflict (tenant_id, usage_date) do update set
                prompt_tokens = usage_record.prompt_tokens + excluded.prompt_tokens,
                completion_tokens = usage_record.completion_tokens + excluded.completion_tokens,
                total_tokens = usage_record.total_tokens + excluded.total_tokens,
                request_count = usage_record.request_count + 1,
                updated_on = excluded.updated_on
            """)
    void add(@Param("tenantId") Long tenantId, @Param("date") LocalDate date, @Param("prompt") long prompt,
             @Param("completion") long completion, @Param("total") long total, @Param("now") Instant now);

    @Transactional
    @Modifying
    @Query(nativeQuery = true, value = "delete from usage_record where usage_date < :before")
    int purgeBefore(@Param("before") LocalDate before);
}
