package com.ayushstwt.supportdesk.repository;

import com.ayushstwt.supportdesk.entity.KnowledgeEntry;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface KnowledgeEntryRepository extends JpaRepository<KnowledgeEntry, Long> {

    Optional<KnowledgeEntry> findByIdAndTenantId(Long id, Long tenantId);

    Page<KnowledgeEntry> findByTenantId(Long tenantId, Pageable pageable);

    Page<KnowledgeEntry> findByTenantIdAndCategory(Long tenantId, String category, Pageable pageable);

    List<KnowledgeEntry> findByTenantIdAndActiveTrue(Long tenantId);

    boolean existsByTenantIdAndTitle(Long tenantId, String title);

    boolean existsByTenantIdAndTitleAndIdNot(Long tenantId, String title, Long id);

    @Query("select coalesce(sum(e.tokenEstimate), 0) from KnowledgeEntry e where e.tenant.id = :tenantId")
    long sumTokenEstimateByTenantId(@Param("tenantId") Long tenantId);
}
