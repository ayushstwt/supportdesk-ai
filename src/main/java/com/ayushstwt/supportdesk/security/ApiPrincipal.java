package com.ayushstwt.supportdesk.security;

/** Who is calling. The admin has neither a tenant nor a key id. */
public record ApiPrincipal(Long tenantId, Long keyId) {

    public static final ApiPrincipal ADMIN = new ApiPrincipal(null, null);

    public boolean isAdmin() {
        return tenantId == null;
    }
}
