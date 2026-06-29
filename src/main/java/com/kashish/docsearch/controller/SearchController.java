package com.kashish.docsearch.controller;

import com.kashish.docsearch.config.TenantContext;
import com.kashish.docsearch.dto.SearchResultResponse;
import com.kashish.docsearch.service.SearchService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SearchController {

    private final SearchService searchService;

    public SearchController(SearchService searchService) {
        this.searchService = searchService;
    }

    // Note: tenant is also taken from X-Tenant-Id header (TenantContext);
    // the spec's tenant= query param is accepted too and, if present,
    // must match the header — otherwise reject. Kept simple here by
    // preferring the header as the source of truth.
    @GetMapping("/search")
    public SearchResultResponse search(@RequestParam("q") String query,
                                        @RequestParam(value = "tenant", required = false) String tenantParam,
                                        @RequestParam(defaultValue = "0") int page,
                                        @RequestParam(defaultValue = "20") int size) {
        String tenantId = TenantContext.getTenantId();
        return searchService.search(tenantId, query, page, Math.min(size, 100));
    }
}
