package com.kashish.docsearch.config;

import com.kashish.docsearch.exception.RateLimitExceededException;
import com.kashish.docsearch.ratelimit.RateLimiterService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.lang.NonNull;
import org.springframework.web.servlet.HandlerInterceptor;

public class RateLimitInterceptor implements HandlerInterceptor {

    private final RateLimiterService rateLimiterService;

    public RateLimitInterceptor(RateLimiterService rateLimiterService) {
        this.rateLimiterService = rateLimiterService;
    }

    @Override
    public boolean preHandle(@NonNull HttpServletRequest request,
                              @NonNull HttpServletResponse response,
                              @NonNull Object handler) {
        if (request.getRequestURI().startsWith("/actuator")
                || request.getRequestURI().startsWith("/swagger")
                || request.getRequestURI().startsWith("/v3/api-docs")) {
            return true;
        }

        String tenantId = TenantContext.getTenantId();
        if (tenantId != null && !rateLimiterService.tryConsume(tenantId)) {
            throw new RateLimitExceededException(tenantId);
        }
        return true;
    }
}
