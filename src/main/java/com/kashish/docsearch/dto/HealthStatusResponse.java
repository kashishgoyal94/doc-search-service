package com.kashish.docsearch.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Map;

@Getter
@AllArgsConstructor
public class HealthStatusResponse {
    private final String status;
    private final Map<String, String> dependencies;
}
