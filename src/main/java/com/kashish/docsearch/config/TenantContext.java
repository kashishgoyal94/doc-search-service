package com.kashish.docsearch.config;

/**
 * Holds the current tenant ID for the duration of a request.
 * Populated by {@link TenantInterceptor} from the X-Tenant-Id header.
 *
 * Using a ThreadLocal here mirrors the request-scoped tenant resolution
 * pattern used for RBAC/tenant isolation in multi-country payroll systems —
 * every downstream repository/service call reads from here instead of
 * threading a tenantId parameter through every method signature.
 */
public final class TenantContext {

    private static final ThreadLocal<String> CURRENT_TENANT = new ThreadLocal<>();

    private TenantContext() {
    }

    public static void setTenantId(String tenantId) {
        CURRENT_TENANT.set(tenantId);
    }

    public static String getTenantId() {
        return CURRENT_TENANT.get();
    }

    public static void clear() {
        CURRENT_TENANT.remove();
    }
}
