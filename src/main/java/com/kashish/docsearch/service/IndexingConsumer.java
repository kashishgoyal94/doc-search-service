package com.kashish.docsearch.service;

import com.kashish.docsearch.config.RabbitMQConfig;
import com.kashish.docsearch.model.DocumentEntity;
import com.kashish.docsearch.model.DocumentIndex;
import com.kashish.docsearch.repository.DocumentJpaRepository;
import com.kashish.docsearch.repository.DocumentSearchRepository;
import com.kashish.docsearch.util.TagsParser;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * Consumes indexing events and projects the Postgres row into Elasticsearch.
 * On repeated failure the message lands in the DLQ (configured via
 * x-dead-letter-exchange) rather than retrying forever and blocking
 * the queue for other tenants — a classic noisy-neighbor protection.
 */
@Slf4j
@Service
public class IndexingConsumer {

    private final DocumentJpaRepository jpaRepository;
    private final DocumentSearchRepository searchRepository;

    public IndexingConsumer(DocumentJpaRepository jpaRepository, DocumentSearchRepository searchRepository) {
        this.jpaRepository = jpaRepository;
        this.searchRepository = searchRepository;
    }

    @RabbitListener(queues = RabbitMQConfig.INDEXING_QUEUE)
    public void handle(IndexingMessage message) {
        if ("DELETE".equals(message.getAction())) {
            searchRepository.deleteById(message.getDocumentId());
            log.info("Removed document {} from index (tenant={})", message.getDocumentId(), message.getTenantId());
            return;
        }

        Optional<DocumentEntity> entityOpt = jpaRepository.findByIdAndTenantId(
                message.getDocumentId(), message.getTenantId());

        if (entityOpt.isEmpty()) {
            log.warn("Document {} not found for tenant {} during indexing — skipping", message.getDocumentId(), message.getTenantId());
            return;
        }

        DocumentEntity entity = entityOpt.get();
        DocumentIndex index = new DocumentIndex(
                entity.getId(), entity.getTenantId(), entity.getTitle(),
                entity.getContent(), TagsParser.parse(entity.getTags()),
                entity.getCreatedAt().toEpochMilli());

        searchRepository.save(index);

        entity.setIndexStatus(DocumentEntity.IndexStatus.INDEXED);
        jpaRepository.save(entity);

        log.info("Indexed document {} for tenant {}", entity.getId(), entity.getTenantId());
    }
}
