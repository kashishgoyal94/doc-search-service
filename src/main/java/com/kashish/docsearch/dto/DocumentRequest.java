package com.kashish.docsearch.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class DocumentRequest {

    @NotBlank(message = "title is required")
    @Size(max = 500)
    private String title;

    @NotBlank(message = "content is required")
    private String content;

    private String tags;
}
