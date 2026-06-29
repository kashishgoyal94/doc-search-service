package com.kashish.docsearch.service;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Lightweight event published to the indexing queue after a document write. */
@Getter
@AllArgsConstructor
@NoArgsConstructor
public class IndexingMessage {
    private String documentId;
    private String tenantId;
    private String action; // "INDEX" or "DELETE"
}
