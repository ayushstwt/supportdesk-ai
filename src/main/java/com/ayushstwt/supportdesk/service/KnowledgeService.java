package com.ayushstwt.supportdesk.service;

import com.ayushstwt.supportdesk.config.KnowledgeProperties;
import com.ayushstwt.supportdesk.constants.ErrorMessages;
import com.ayushstwt.supportdesk.dto.KnowledgeEntryRequest;
import com.ayushstwt.supportdesk.dto.KnowledgeEntryResponse;
import com.ayushstwt.supportdesk.dto.KnowledgePreviewResponse;
import com.ayushstwt.supportdesk.entity.KnowledgeEntry;
import com.ayushstwt.supportdesk.entity.Tenant;
import com.ayushstwt.supportdesk.exception.KnowledgeLimitException;
import com.ayushstwt.supportdesk.exception.ResourceAlreadyExistException;
import com.ayushstwt.supportdesk.exception.ResourceNotFoundException;
import com.ayushstwt.supportdesk.repository.KnowledgeEntryRepository;
import com.ayushstwt.supportdesk.repository.TenantRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class KnowledgeService {

    private final KnowledgeEntryRepository repository;
    private final TenantRepository tenantRepository;
    private final TenantService tenantService;
    private final KnowledgeContextBuilder contextBuilder;
    private final TokenEstimator tokenEstimator;
    private final KnowledgeProperties properties;
    private final ApplicationEventPublisher events;

    @Transactional
    public KnowledgeEntryResponse create(Long tenantId, KnowledgeEntryRequest request) {
        Tenant tenant = lockTenant(tenantId);
        KnowledgeEntry entry = new KnowledgeEntry();
        entry.setTenant(tenant);
        if (repository.existsByTenantIdAndTitle(tenantId, request.title())) {
            throw titleTaken(request.title());
        }
        return save(tenantId, entry, request);
    }

    @Transactional
    public KnowledgeEntryResponse update(Long tenantId, Long entryId, KnowledgeEntryRequest request) {
        lockTenant(tenantId);
        KnowledgeEntry entry = require(tenantId, entryId);
        if (repository.existsByTenantIdAndTitleAndIdNot(tenantId, request.title(), entryId)) {
            throw titleTaken(request.title());
        }
        return save(tenantId, entry, request);
    }

    @Transactional
    public void delete(Long tenantId, Long entryId) {
        lockTenant(tenantId);
        require(tenantId, entryId).setDeleted(true);
        events.publishEvent(new KnowledgeChangedEvent(tenantId));
    }

    public KnowledgeEntryResponse get(Long tenantId, Long entryId) {
        tenantService.require(tenantId);
        return KnowledgeEntryResponse.from(tenantId, require(tenantId, entryId));
    }

    public Page<KnowledgeEntryResponse> list(Long tenantId, String category, Pageable pageable) {
        tenantService.require(tenantId);
        Page<KnowledgeEntry> page = StringUtils.hasText(category)
                ? repository.findByTenantIdAndCategory(tenantId, category, pageable)
                : repository.findByTenantId(tenantId, pageable);
        return page.map(entry -> KnowledgeEntryResponse.from(tenantId, entry));
    }

    public KnowledgePreviewResponse preview(Long tenantId) {
        tenantService.require(tenantId);
        KnowledgeContext context = contextBuilder.build(tenantId);
        return new KnowledgePreviewResponse(context.text(), context.tokensUsed(), context.usedTitles(),
                context.droppedTitles());
    }

    private KnowledgeEntryResponse save(Long tenantId, KnowledgeEntry entry, KnowledgeEntryRequest request) {
        int tokens = tokenEstimator.estimate(KnowledgeContextBuilder.format(request.title(), request.content()));
        checkLimits(tenantId, entry.getTokenEstimate(), tokens);

        entry.setTitle(request.title());
        entry.setContent(request.content());
        entry.setCategory(request.category());
        entry.setPriority(request.priority() == null ? 0 : request.priority());
        entry.setTokenEstimate(tokens);
        KnowledgeEntry saved;
        try {
            saved = repository.saveAndFlush(entry);
        } catch (DataIntegrityViolationException e) {
            throw titleTaken(request.title());
        }
        events.publishEvent(new KnowledgeChangedEvent(tenantId));
        return KnowledgeEntryResponse.from(tenantId, saved);
    }

    private void checkLimits(Long tenantId, int previousTokens, int tokens) {
        if (tokens > properties.maxEntryTokens()) {
            throw new KnowledgeLimitException("per-entry", properties.maxEntryTokens());
        }
        // A tenant already over a lowered limit may still make entries smaller
        long total = repository.sumTokenEstimateByTenantId(tenantId) - previousTokens + tokens;
        if (tokens > previousTokens && total > properties.maxTotalTokensPerTenant()) {
            throw new KnowledgeLimitException("per-tenant", properties.maxTotalTokensPerTenant());
        }
    }

    private Tenant lockTenant(Long tenantId) {
        return tenantRepository.findForUpdate(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.E001, tenantId));
    }

    private KnowledgeEntry require(Long tenantId, Long entryId) {
        return repository.findByIdAndTenantId(entryId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.E010, entryId));
    }

    private static ResourceAlreadyExistException titleTaken(String title) {
        return new ResourceAlreadyExistException(ErrorMessages.E009, "Knowledge entry with title " + title);
    }
}
