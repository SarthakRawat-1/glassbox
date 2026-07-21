package dev.glassbox.service;

import dev.glassbox.domain.MemorySource;
import java.util.UUID;

public record IngestionChunk(
        MemorySource source,
        String title,
        String content,
        String sourceUrl,
        String externalId,
        UUID parentDocumentId,
        int chunkIndex,
        String contentHash,
        String metadata,
        double importanceScore
) {
}
