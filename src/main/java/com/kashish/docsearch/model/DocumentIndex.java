package com.kashish.docsearch.model;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.elasticsearch.annotations.Document;
import org.springframework.data.elasticsearch.annotations.Field;
import org.springframework.data.elasticsearch.annotations.FieldType;

import java.util.List;

/**
 * Elasticsearch document representation used purely for search/ranking.
 *
 * Multi-tenancy note: we use a SHARED index with a filtered tenantId field
 * rather than one index per tenant. With 10M+ docs across many tenants,
 * per-tenant indices would multiply shard overhead and hurt cluster
 * stability (Elasticsearch recommends capping shard count per node).
 * A shared index + mandatory tenantId term filter on every query gives
 * tenant isolation without the operational cost. Trade-off: a forgotten
 * filter would cross-tenant-leak, so the filter is enforced once in the
 * repository layer (see DocumentSearchRepository), never left to callers.
 */
@Document(indexName = "documents")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class DocumentIndex {

    @Id
    private String id;

    @Field(type = FieldType.Keyword)
    private String tenantId;

    @Field(type = FieldType.Text, analyzer = "standard")
    private String title;

    @Field(type = FieldType.Text, analyzer = "standard")
    private String content;

    /** Parsed from comma-separated Postgres value; keyword list enables tag faceting. */
    @Field(type = FieldType.Keyword)
    private List<String> tags;

    @Field(type = FieldType.Date)
    private Long createdAtEpoch;
}
