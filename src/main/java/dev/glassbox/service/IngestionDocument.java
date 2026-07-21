package dev.glassbox.service;

import dev.glassbox.domain.MemorySource;
import java.util.Map;

public record IngestionDocument(
        MemorySource source,
        String title,
        String content,
        String sourceUrl,
        String externalId,
        Double requestedImportance,
        Map<String, Object> sourceFields
) {
    public IngestionDocument(
            MemorySource source,
            String title,
            String content,
            String sourceUrl,
            String externalId,
            Double requestedImportance
    ) {
        this(source, title, content, sourceUrl, externalId, requestedImportance, Map.of());
    }
}
