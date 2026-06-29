package com.kashish.docsearch.health;

import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.stereotype.Component;

@Component("elasticsearch")
public class ElasticsearchHealthIndicator implements HealthIndicator {

    private final ElasticsearchOperations operations;

    public ElasticsearchHealthIndicator(ElasticsearchOperations operations) {
        this.operations = operations;
    }

    @Override
    public Health health() {
        try {
            boolean exists = operations.indexOps(com.kashish.docsearch.model.DocumentIndex.class).exists();
            return exists ? Health.up().withDetail("index", "documents").build()
                          : Health.down().withDetail("reason", "index missing").build();
        } catch (Exception e) {
            return Health.down(e).build();
        }
    }
}
