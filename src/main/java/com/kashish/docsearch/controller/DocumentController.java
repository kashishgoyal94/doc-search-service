package com.kashish.docsearch.controller;

import com.kashish.docsearch.config.TenantContext;
import com.kashish.docsearch.dto.DocumentRequest;
import com.kashish.docsearch.dto.DocumentResponse;
import com.kashish.docsearch.service.DocumentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/documents")
public class DocumentController {

    private final DocumentService documentService;

    public DocumentController(DocumentService documentService) {
        this.documentService = documentService;
    }

    @PostMapping
    public ResponseEntity<DocumentResponse> create(@Valid @RequestBody DocumentRequest request) {
        var entity = documentService.create(TenantContext.getTenantId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(DocumentResponse.from(entity));
    }

    @GetMapping("/{id}")
    public ResponseEntity<DocumentResponse> getById(@PathVariable String id) {
        var entity = documentService.getById(TenantContext.getTenantId(), id);
        return ResponseEntity.ok(DocumentResponse.from(entity));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        documentService.delete(TenantContext.getTenantId(), id);
        return ResponseEntity.noContent().build();
    }
}
