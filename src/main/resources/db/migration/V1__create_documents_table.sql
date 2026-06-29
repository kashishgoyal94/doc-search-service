CREATE TABLE documents (
    id              VARCHAR(36) PRIMARY KEY,
    tenant_id       VARCHAR(100) NOT NULL,
    title           VARCHAR(500) NOT NULL,
    content         TEXT NOT NULL,
    tags            VARCHAR(200),
    index_status    VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    created_at      TIMESTAMP NOT NULL DEFAULT now(),
    updated_at      TIMESTAMP NOT NULL DEFAULT now()
);

CREATE INDEX idx_documents_tenant ON documents (tenant_id);
CREATE INDEX idx_documents_tenant_status ON documents (tenant_id, index_status);
