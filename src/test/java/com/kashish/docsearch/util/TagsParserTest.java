package com.kashish.docsearch.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TagsParserTest {

    @Test
    void parse_splitsCommaSeparatedTags() {
        assertThat(TagsParser.parse("finance, quarterly ,ops"))
                .containsExactly("finance", "quarterly", "ops");
    }

    @Test
    void parse_blankReturnsEmptyList() {
        assertThat(TagsParser.parse(null)).isEmpty();
        assertThat(TagsParser.parse("  ")).isEmpty();
    }
}
