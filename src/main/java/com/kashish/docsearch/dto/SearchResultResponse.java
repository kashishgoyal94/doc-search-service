package com.kashish.docsearch.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.List;

@Getter
@AllArgsConstructor
public class SearchResultResponse {
    private final String query;
    private final long totalHits;
    private final long tookMillis;
    private final List<SearchHit> results;
    private final List<TagFacet> tagFacets;

    @Getter
    @AllArgsConstructor
    public static class SearchHit {
        private final String id;
        private final String title;
        private final String highlightedSnippet;
        private final double score;
    }

    @Getter
    @AllArgsConstructor
    public static class TagFacet {
        private final String tag;
        private final long count;
    }
}
