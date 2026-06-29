package com.kashish.docsearch.repository;

import com.kashish.docsearch.model.DocumentEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface DocumentJpaRepository extends JpaRepository<DocumentEntity, String> {

    // Tenant-scoped lookup — every read path MUST filter by tenantId
    // to enforce isolation; never expose a findById(id) without it.
    Optional<DocumentEntity> findByIdAndTenantId(String id, String tenantId);

    boolean existsByIdAndTenantId(String id, String tenantId);
}
