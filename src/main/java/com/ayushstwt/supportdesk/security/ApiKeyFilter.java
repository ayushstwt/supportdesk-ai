package com.ayushstwt.supportdesk.security;

import com.ayushstwt.supportdesk.service.ApiKeyService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Optional;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Authenticates the caller from a header. A bad key leaves the request anonymous, so every kind of
 * bad key gets the same answer as no key. Not a bean: it must run only inside the security chain.
 */
class ApiKeyFilter extends OncePerRequestFilter {

    static final String ADMIN_HEADER = "X-Admin-Key";
    static final String TENANT_HEADER = "X-API-Key";

    private final ApiKeyService apiKeyService;
    private final String adminKey;

    ApiKeyFilter(ApiKeyService apiKeyService, String adminKey) {
        this.apiKeyService = apiKeyService;
        this.adminKey = adminKey;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        authenticate(request).ifPresent(principal -> {
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(principal, null,
                    AuthorityUtils.createAuthorityList(principal.isAdmin() ? "ROLE_ADMIN" : "ROLE_TENANT")));
            SecurityContextHolder.setContext(context);
        });
        chain.doFilter(request, response);
    }

    // The admin header wins when both are sent
    private Optional<ApiPrincipal> authenticate(HttpServletRequest request) {
        String admin = request.getHeader(ADMIN_HEADER);
        if (admin != null) {
            return !adminKey.isEmpty() && ApiKeys.sameSecret(admin, adminKey)
                    ? Optional.of(ApiPrincipal.ADMIN) : Optional.empty();
        }
        String key = request.getHeader(TENANT_HEADER);
        return key == null ? Optional.empty() : apiKeyService.authenticate(key);
    }
}
