package com.kashish.docsearch.util;

import java.util.Arrays;
import java.util.List;

public final class TagsParser {

    private TagsParser() {
    }

    public static List<String> parse(String tags) {
        if (tags == null || tags.isBlank()) {
            return List.of();
        }
        return Arrays.stream(tags.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }
}
