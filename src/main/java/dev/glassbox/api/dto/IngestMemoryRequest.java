package dev.glassbox.api.dto;

import dev.glassbox.domain.MemorySource;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record IngestMemoryRequest(
        @NotNull MemorySource source,
        @Size(max = 50000) String content,
        String url,
        String repository,
        String path,
        Integer limit,
        Double importanceScore
) {
}
