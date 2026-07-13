package com.kashish.docsearch.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * System-of-record for a document, stored in PostgreSQL.
 *
 * Why Postgres is the source of truth and Elasticsearch is a derived index:
 * ES is excellent at ranked full-text search but is not ACID and is awkward
 * as a system of record (no real transactions, eventually-consistent
 * refresh interval). Postgres gives us durability, transactional writes,
 * and a clean place to enforce tenant_id foreign keys / row-level isolation.
 * The ES document is rebuilt async from this row via the indexing queue.
 */
@Entity
@Table(name = "documents", indexes = {
        @Index(name = "idx_documents_tenant", columnList = "tenant_id")
})
@Getter
@Setter
@NoArgsConstructor
public class DocumentEntity {

    @Id
    private String id;

    @Column(name = "tenant_id", nullable = false, length = 100)
    private String tenantId;

    @Column(nullable = false, length = 500)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(length = 200)
    private String tags;

    @Enumerated(EnumType.STRING)
    @Column(name = "index_status", nullable = false)
    private IndexStatus indexStatus = IndexStatus.PENDING;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public enum IndexStatus {
        PENDING, INDEXED, FAILED, DELETED
    }
}
