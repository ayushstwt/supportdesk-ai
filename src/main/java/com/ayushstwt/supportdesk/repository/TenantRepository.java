package com.ayushstwt.supportdesk.repository;

import com.ayushstwt.supportdesk.entity.Tenant;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TenantRepository extends JpaRepository<Tenant, Long> {

    boolean existsBySlug(String slug);
}
