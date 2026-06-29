package com.kashish.docsearch.config;

import com.kashish.docsearch.exception.MissingTenantException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.lang.NonNull;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Resolves tenant identity from the X-Tenant-Id header on every request.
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

        String tenantId = request.getHeader(TENANT_HEADER);
        if (tenantId == null || tenantId.isBlank()) {
            throw new MissingTenantException("Missing required header: " + TENANT_HEADER);
        }
        TenantContext.setTenantId(tenantId.trim());
        return true;
    }

    @Override
    public void afterCompletion(@NonNull HttpServletRequest request,
                                 @NonNull HttpServletResponse response,
                                 @NonNull Object handler, Exception ex) {
        TenantContext.clear();
    }
}
