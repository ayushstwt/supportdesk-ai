package com.ayushstwt.supportdesk.repository;

import com.ayushstwt.supportdesk.entity.AuditLog;
import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    @Transactional
    @Modifying
    @Query(nativeQuery = true, value = "delete from audit_log where created_on < :before")
    int purgeBefore(@Param("before") Instant before);
}
