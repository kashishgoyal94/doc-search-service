package com.kashish.docsearch.config;

import com.kashish.docsearch.exception.MissingTenantException;
import com.kashish.docsearch.exception.TenantMismatchException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.lang.NonNull;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Resolves tenant identity from the X-Tenant-Id header on every request.
 * GET /search also accepts a {@code tenant} query param (per the API spec);
 * when both are present they must match.
 *
 * Header-based tenancy was chosen over path-based (/{tenantId}/documents)
 * because it keeps the URL/resource model clean and matches how most
 * B2B SaaS API gateways already inject tenant identity (e.g. after JWT
 * validation, the gateway/auth filter stamps X-Tenant-Id from the token claims).
 * In production this header would be set by a trusted auth filter, NOT
 * accepted blindly from the client — see docs/architecture.md "Security" section.
 */
public class TenantInterceptor implements HandlerInterceptor {

    public static final String TENANT_HEADER = "X-Tenant-Id";
    public static final String TENANT_QUERY_PARAM = "tenant";

    @Override
    public boolean preHandle(@NonNull HttpServletRequest request,
                              @NonNull HttpServletResponse response,
                              @NonNull Object handler) {
        // Health/actuator endpoints don't require tenant context
        if (request.getRequestURI().startsWith("/actuator")
                || request.getRequestURI().startsWith("/swagger")
                || request.getRequestURI().startsWith("/v3/api-docs")) {
            return true;
        }

        String headerTenant = trimToNull(request.getHeader(TENANT_HEADER));
        String queryTenant = isSearchRequest(request)
                ? trimToNull(request.getParameter(TENANT_QUERY_PARAM))
                : null;

        if (headerTenant != null && queryTenant != null && !headerTenant.equals(queryTenant)) {
            throw new TenantMismatchException(headerTenant, queryTenant);
        }

        String tenantId = headerTenant != null ? headerTenant : queryTenant;
        if (tenantId == null) {
            String hint = isSearchRequest(request)
                    ? "Provide X-Tenant-Id header or tenant query param"
                    : "Missing required header: " + TENANT_HEADER;
            throw new MissingTenantException(hint);
        }

        TenantContext.setTenantId(tenantId);
        return true;
    }

    private static boolean isSearchRequest(HttpServletRequest request) {
        return "GET".equalsIgnoreCase(request.getMethod())
                && request.getRequestURI().startsWith("/search");
    }

    private static String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    @Override
    public void afterCompletion(@NonNull HttpServletRequest request,
                                 @NonNull HttpServletResponse response,
                                 @NonNull Object handler, Exception ex) {
        TenantContext.clear();
    }
}
