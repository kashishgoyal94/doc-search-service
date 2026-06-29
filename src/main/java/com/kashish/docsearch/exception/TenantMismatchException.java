package com.kashish.docsearch.exception;

public class TenantMismatchException extends RuntimeException {

    public TenantMismatchException(String headerTenant, String queryTenant) {
        super("X-Tenant-Id header (" + headerTenant + ") does not match tenant query param (" + queryTenant + ")");
    }
}
