package com.ayushstwt.supportdesk.repository;

import com.ayushstwt.supportdesk.entity.PromptConfig;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PromptConfigRepository extends JpaRepository<PromptConfig, Long> {

    Optional<PromptConfig> findByTenantId(Long tenantId);
}
