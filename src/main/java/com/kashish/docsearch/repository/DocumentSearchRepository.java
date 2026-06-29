package com.kashish.docsearch.repository;

import com.kashish.docsearch.model.DocumentIndex;
import org.springframework.data.elasticsearch.repository.ElasticsearchRepository;

public interface DocumentSearchRepository extends ElasticsearchRepository<DocumentIndex, String> {
}
