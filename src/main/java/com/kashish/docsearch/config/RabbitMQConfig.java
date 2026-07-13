package com.kashish.docsearch.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Async indexing pipeline: API writes to Postgres synchronously (fast,
 * durable), then publishes an event here. A separate consumer indexes
 * into Elasticsearch. This decouples write latency from ES indexing
 * latency/availability — if ES is briefly down, writes still succeed
 * and the queue buffers the backlog instead of failing the request.
 *
 * Dead-letter queue catches documents that fail indexing repeatedly
 * (e.g. malformed content) so they don't block the rest of the queue.
 */
@Configuration
public class RabbitMQConfig {

    public static final String INDEXING_EXCHANGE = "doc-search.indexing.exchange";
    public static final String INDEXING_QUEUE = "doc-search.indexing.queue";
    public static final String INDEXING_ROUTING_KEY = "doc.index";

    public static final String DLQ_EXCHANGE = "doc-search.indexing.dlx";
    public static final String DLQ_QUEUE = "doc-search.indexing.dlq";

    @Bean
    public TopicExchange indexingExchange() {
        return new TopicExchange(INDEXING_EXCHANGE);
    }

    @Bean
    public Queue indexingQueue() {
        return QueueBuilder.durable(INDEXING_QUEUE)
                .withArgument("x-dead-letter-exchange", DLQ_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", "doc.index.dlq")
                .build();
    }

    @Bean
    public Binding indexingBinding() {
        return BindingBuilder.bind(indexingQueue()).to(indexingExchange()).with(INDEXING_ROUTING_KEY);
    }

    @Bean
    public TopicExchange dlxExchange() {
        return new TopicExchange(DLQ_EXCHANGE);
    }

    @Bean
    public Queue dlqQueue() {
        return QueueBuilder.durable(DLQ_QUEUE).build();
    }

    @Bean
    public Binding dlqBinding() {
        return BindingBuilder.bind(dlqQueue()).to(dlxExchange()).with("doc.index.dlq");
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new org.springframework.amqp.support.converter.Jackson2JsonMessageConverter();
    }
}
