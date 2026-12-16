package com.ayushstwt.supportdesk.service;

import com.ayushstwt.supportdesk.constants.ErrorMessages;
import com.ayushstwt.supportdesk.dto.PromptConfigRequest;
import com.ayushstwt.supportdesk.dto.PromptConfigResponse;
import com.ayushstwt.supportdesk.entity.PromptConfig;
import com.ayushstwt.supportdesk.entity.Tenant;
import com.ayushstwt.supportdesk.exception.ResourceAlreadyExistException;
import com.ayushstwt.supportdesk.repository.PromptConfigRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PromptConfigService {

    private final TenantService tenantService;
    private final PromptConfigRepository promptConfigRepository;

    public PromptConfigResponse get(Long tenantId) {
        tenantService.require(tenantId);
        return promptConfigRepository.findByTenantId(tenantId)
                .map(config -> toResponse(tenantId, config))
                .orElseGet(() -> new PromptConfigResponse(tenantId, PromptService.DEFAULT_TONE,
                        PromptService.DEFAULT_LANGUAGE, PromptService.DEFAULT_TEMPLATE, null, false));
    }

    @Transactional
    public PromptConfigResponse save(Long tenantId, PromptConfigRequest request) {
        Tenant tenant = tenantService.require(tenantId);
        PromptConfig config = promptConfigRepository.findByTenantId(tenantId).orElseGet(() -> {
            PromptConfig created = new PromptConfig();
            created.setTenant(tenant);
            return created;
        });
        config.setTone(request.tone());
        config.setLanguage(request.language());
        config.setSystemTemplate(StringUtils.hasText(request.systemTemplate()) ? request.systemTemplate() : null);
        config.setRules(request.rules());
        try {
            return toResponse(tenantId, promptConfigRepository.saveAndFlush(config));
        } catch (DataIntegrityViolationException e) {
            // Two first-time saves for the same tenant at once
            throw new ResourceAlreadyExistException(ErrorMessages.E009, "Prompt config for tenant " + tenantId);
        }
    }

    private static PromptConfigResponse toResponse(Long tenantId, PromptConfig config) {
        String template = config.getSystemTemplate() == null
                ? PromptService.DEFAULT_TEMPLATE : config.getSystemTemplate();
        return new PromptConfigResponse(tenantId, config.getTone(), config.getLanguage(), template,
                config.getRules(), true);
    }
}
