package com.ayushstwt.supportdesk.service;

import com.ayushstwt.supportdesk.constants.ErrorMessages;
import com.ayushstwt.supportdesk.dto.ApiKeyCreatedResponse;
import com.ayushstwt.supportdesk.dto.ApiKeyResponse;
import com.ayushstwt.supportdesk.entity.Tenant;
import com.ayushstwt.supportdesk.entity.TenantApiKey;
import com.ayushstwt.supportdesk.exception.ResourceNotFoundException;
import com.ayushstwt.supportdesk.exception.ServiceException;
import com.ayushstwt.supportdesk.repository.TenantApiKeyRepository;
import com.ayushstwt.supportdesk.repository.TenantRepository;
import com.ayushstwt.supportdesk.security.ApiKeys;
import com.ayushstwt.supportdesk.security.ApiPrincipal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ApiKeyService {

    private static final Duration LAST_USED_PRECISION = Duration.ofMinutes(1);

    private final TenantApiKeyRepository repository;
    private final TenantRepository tenantRepository;
    private final Clock clock;

    /** The returned key cannot be read again: only its hash is stored. */
    @Transactional
    public ApiKeyCreatedResponse create(Long tenantId, String label, Instant expiresAt) {
        ApiKeys.Generated generated = ApiKeys.generate();
        TenantApiKey apiKey = new TenantApiKey();
        apiKey.setTenant(requireTenant(tenantId));
        apiKey.setKeyPrefix(generated.prefix());
        apiKey.setKeyHash(ApiKeys.hash(generated.key()));
        apiKey.setLabel(label);
        apiKey.setExpiresAt(expiresAt == null ? null : expiresAt.truncatedTo(ChronoUnit.MICROS));
        return ApiKeyCreatedResponse.from(repository.saveAndFlush(apiKey), generated.key());
    }

    public Page<ApiKeyResponse> list(Long tenantId, Pageable pageable) {
        requireTenant(tenantId);
        return repository.findByTenantId(tenantId, pageable).map(ApiKeyResponse::from);
    }

    /** Revoking a revoked key changes nothing. */
    @Transactional
    public void revoke(Long tenantId, Long keyId, ApiPrincipal caller) {
        TenantApiKey apiKey = repository.findByIdAndTenantId(keyId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.E016, keyId));
        // Stops a tenant from locking itself out by accident
        if (Objects.equals(apiKey.getId(), caller.keyId())) {
            throw new ServiceException(ErrorMessages.E015);
        }
        if (apiKey.getRevokedAt() == null) {
            apiKey.setRevokedAt(now());
        }
    }

    /** Who the key belongs to, or empty if it is malformed, unknown, revoked or expired. */
    // Outside the read-only transaction of this class, because it records the use
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public Optional<ApiPrincipal> authenticate(String key) {
        Instant now = now();
        return ApiKeys.prefixOf(key)
                .flatMap(prefix -> repository.findByPrefix(prefix).stream()
                        .filter(candidate -> ApiKeys.matchesHash(key, candidate.getKeyHash()))
                        .findFirst())
                .filter(apiKey -> apiKey.isActive() && apiKey.getTenant().isActive())
                .filter(apiKey -> apiKey.getRevokedAt() == null)
                .filter(apiKey -> apiKey.getExpiresAt() == null || apiKey.getExpiresAt().isAfter(now))
                .map(apiKey -> {
                    recordUse(apiKey, now);
                    return new ApiPrincipal(apiKey.getTenant().getId(), apiKey.getId());
                });
    }

    // At most one write a minute for each key, so that reads stay reads
    private void recordUse(TenantApiKey apiKey, Instant now) {
        Instant threshold = now.minus(LAST_USED_PRECISION);
        if (apiKey.getLastUsedAt() == null || apiKey.getLastUsedAt().isBefore(threshold)) {
            repository.recordUse(apiKey.getId(), now, threshold);
        }
    }

    private Tenant requireTenant(Long tenantId) {
        return tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorMessages.E001, tenantId));
    }

    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }
}
