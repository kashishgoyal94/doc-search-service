package com.kashish.docsearch.service;

import com.kashish.docsearch.dto.DocumentRequest;
import com.kashish.docsearch.exception.DocumentNotFoundException;
import com.kashish.docsearch.model.DocumentEntity;
import com.kashish.docsearch.repository.DocumentJpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/**
 * Owns the write path: Postgres write is synchronous and transactional
 * (so a client gets a durable 201 immediately); the Elasticsearch
 * projection happens asynchronously via the indexing queue. This means
 * there's a short window (until the queue is drained, typically <1s)
 * where a document exists and is retrievable by ID but not yet
 * searchable — an explicit eventual-consistency trade-off documented
 * in the architecture doc's "Consistency model" section.
 */
@Service
public class DocumentService {

    private final DocumentJpaRepository repository;
    private final IndexingPublisher indexingPublisher;

    public DocumentService(DocumentJpaRepository repository, IndexingPublisher indexingPublisher) {
        this.repository = repository;
        this.indexingPublisher = indexingPublisher;
    }

    @Transactional
    public DocumentEntity create(String tenantId, DocumentRequest request) {
        DocumentEntity entity = new DocumentEntity();
        entity.setId(UUID.randomUUID().toString());
        entity.setTenantId(tenantId);
        entity.setTitle(request.getTitle());
        entity.setContent(request.getContent());
        entity.setTags(request.getTags());
        entity.setIndexStatus(DocumentEntity.IndexStatus.PENDING);
        entity.setCreatedAt(Instant.now());
        entity.setUpdatedAt(Instant.now());

        DocumentEntity saved = repository.save(entity);
        indexingPublisher.publishIndex(saved.getId(), tenantId);
        return saved;
    }

    public DocumentEntity getById(String tenantId, String id) {
        return repository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new DocumentNotFoundException(id));
    }

    @Transactional
    public void delete(String tenantId, String id) {
        DocumentEntity entity = getById(tenantId, id);
        entity.setIndexStatus(DocumentEntity.IndexStatus.DELETED);
        repository.save(entity);
        indexingPublisher.publishDelete(id, tenantId);
        // Note: we soft-delete in Postgres (status=DELETED) but hard-delete
        // from the ES index immediately, since search should never surface
        // deleted docs even during the async window. A scheduled job can
        // hard-delete soft-deleted Postgres rows after a retention period.
    }
}
