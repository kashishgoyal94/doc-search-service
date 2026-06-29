package com.kashish.docsearch.service;

import com.kashish.docsearch.config.RabbitMQConfig;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

@Service
public class IndexingPublisher {

    private final RabbitTemplate rabbitTemplate;

    public IndexingPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void publishIndex(String documentId, String tenantId) {
        rabbitTemplate.convertAndSend(
                RabbitMQConfig.INDEXING_EXCHANGE,
                RabbitMQConfig.INDEXING_ROUTING_KEY,
                new IndexingMessage(documentId, tenantId, "INDEX"));
    }

    public void publishDelete(String documentId, String tenantId) {
        rabbitTemplate.convertAndSend(
                RabbitMQConfig.INDEXING_EXCHANGE,
                RabbitMQConfig.INDEXING_ROUTING_KEY,
                new IndexingMessage(documentId, tenantId, "DELETE"));
    }
}
