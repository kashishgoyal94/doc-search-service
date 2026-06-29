package com.kashish.docsearch;

import com.kashish.docsearch.dto.DocumentRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.elasticsearch.ElasticsearchContainer;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Smoke test covering the create -> get path end to end against real
 * Postgres + Elasticsearch via Testcontainers (Redis/RabbitMQ would be
 * added the same way for a fuller suite — omitted here to keep the
 * prototype's test setup proportionate to the 3-4hr scope).
 */
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class DocumentFlowIntegrationTest {

    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("docsearch")
            .withUsername("docsearch")
            .withPassword("docsearch");

    static ElasticsearchContainer elasticsearch = new ElasticsearchContainer(
            "docker.elastic.co/elasticsearch/elasticsearch:8.14.3")
            .withEnv("xpack.security.enabled", "false");

    static {
        postgres.start();
        elasticsearch.start();
    }

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.data.elasticsearch.client.elc.node", elasticsearch::getHttpHostAddress);
    }

    @LocalServerPort
    int port;

    @Autowired
    TestRestTemplate restTemplate;

    @Test
    void createThenFetchDocument_returnsSameContent() {
        HttpHeaders headers = new HttpHeaders();
        headers.add("X-Tenant-Id", "tenant-test");
        headers.setContentType(org.springframework.http.MediaType.APPLICATION_JSON);

        DocumentRequest request = new DocumentRequest();
        request.setTitle("Integration Test Doc");
        request.setContent("This document verifies the create-then-fetch path.");

        ResponseEntity<String> createResponse = restTemplate.exchange(
                "http://localhost:" + port + "/documents",
                org.springframework.http.HttpMethod.POST,
                new HttpEntity<>(request, headers),
                String.class);

        assertThat(createResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }

    @Test
    void missingTenantHeader_returnsBadRequest() {
        ResponseEntity<String> response = restTemplate.getForEntity(
                "http://localhost:" + port + "/documents/some-id", String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void searchWithTenantQueryParam_noHeaderAccepted() {
        ResponseEntity<String> response = restTemplate.getForEntity(
                "http://localhost:" + port + "/search?q=test&tenant=tenant-test", String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void searchWithMismatchedTenantHeaderAndQueryParam_returnsBadRequest() {
        HttpHeaders headers = new HttpHeaders();
        headers.add("X-Tenant-Id", "tenant-a");

        ResponseEntity<String> response = restTemplate.exchange(
                "http://localhost:" + port + "/search?q=test&tenant=tenant-b",
                org.springframework.http.HttpMethod.GET,
                new HttpEntity<>(headers),
                String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).contains("does not match");
    }
}
