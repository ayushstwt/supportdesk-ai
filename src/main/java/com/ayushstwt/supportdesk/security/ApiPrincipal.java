package com.ayushstwt.supportdesk.security;

/** Who is calling. The admin has no tenant. */
public record ApiPrincipal(Long tenantId) {

    public static final ApiPrincipal ADMIN = new ApiPrincipal(null);

    public boolean isAdmin() {
        return tenantId == null;
    }
}
