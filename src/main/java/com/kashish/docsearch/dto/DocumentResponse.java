package com.kashish.docsearch.dto;

import com.kashish.docsearch.model.DocumentEntity;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.time.Instant;

@Getter
@AllArgsConstructor
public class DocumentResponse {
    private final String id;
    private final String tenantId;
    private final String title;
    private final String content;
    private final String tags;
    private final String indexStatus;
    private final Instant createdAt;
    private final Instant updatedAt;

    public static DocumentResponse from(DocumentEntity entity) {
        return new DocumentResponse(
                entity.getId(), entity.getTenantId(), entity.getTitle(),
                entity.getContent(), entity.getTags(),
                entity.getIndexStatus().name(), entity.getCreatedAt(), entity.getUpdatedAt());
    }
}
