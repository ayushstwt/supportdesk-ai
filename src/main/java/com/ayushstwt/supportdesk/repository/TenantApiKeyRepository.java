package com.ayushstwt.supportdesk.repository;

import com.ayushstwt.supportdesk.entity.TenantApiKey;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface TenantApiKeyRepository extends JpaRepository<TenantApiKey, Long> {

    @Query("select k from TenantApiKey k join fetch k.tenant where k.keyPrefix = :prefix")
    List<TenantApiKey> findByPrefix(@Param("prefix") String prefix);

    Page<TenantApiKey> findByTenantId(Long tenantId, Pageable pageable);

    Optional<TenantApiKey> findByIdAndTenantId(Long id, Long tenantId);

    /** Writes only if no use was recorded since the threshold, also when requests arrive together. */
    @Transactional
    @Modifying
    @Query("update TenantApiKey k set k.lastUsedAt = :now"
            + " where k.id = :id and (k.lastUsedAt is null or k.lastUsedAt < :threshold)")
    int recordUse(@Param("id") Long id, @Param("now") Instant now, @Param("threshold") Instant threshold);
}
