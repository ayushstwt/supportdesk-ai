package com.ayushstwt.supportdesk.service;

import com.ayushstwt.supportdesk.constants.ErrorMessages;
import com.ayushstwt.supportdesk.dto.TenantCreateRequest;
import com.ayushstwt.supportdesk.dto.TenantCreatedResponse;
import com.ayushstwt.supportdesk.dto.TenantResponse;
import com.ayushstwt.supportdesk.entity.Tenant;
import com.ayushstwt.supportdesk.exception.ResourceAlreadyExistException;
import com.ayushstwt.supportdesk.exception.ResourceNotFoundException;
import com.ayushstwt.supportdesk.repository.TenantRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TenantService {

    private final TenantRepository tenantRepository;
    private final ApiKeyService apiKeyService;

    @Transactional
    public TenantCreatedResponse create(TenantCreateRequest request) {
        if (tenantRepository.existsBySlug(request.slug())) {
            throw slugTaken(request.slug());
        }
        Tenant tenant = new Tenant();
        tenant.setName(request.name());
        tenant.setSlug(request.slug());
        tenant.setPlan(request.plan());
        try {
            tenantRepository.saveAndFlush(tenant);
        } catch (DataIntegrityViolationException e) {
            // Lost a race, or the slug belongs to a soft-deleted tenant
            throw slugTaken(request.slug());
        }
        // Same transaction: a tenant is never left without its first key
        return TenantCreatedResponse.from(TenantResponse.from(tenant),
                apiKeyService.create(tenant.getId(), "default", null));
    }

    public TenantResponse get(Long tenantId) {
        return TenantResponse.from(require(tenantId));
    }

    public Page<TenantResponse> list(Pageable pageable) {
        return tenantRepository.findAll(pageable).map(TenantResponse::from);
    }

    Tenant require(Long tenantId) {
        return tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.E001, tenantId));
    }

    private static ResourceAlreadyExistException slugTaken(String slug) {
        return new ResourceAlreadyExistException(ErrorMessages.E009, "Tenant with slug " + slug);
    }
}
