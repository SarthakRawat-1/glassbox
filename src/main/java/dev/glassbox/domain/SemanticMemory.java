package dev.glassbox.domain;

import java.time.OffsetDateTime;
import java.util.UUID;

public record SemanticMemory(
        UUID id,
        String content,
        MemorySource source,
        double importanceScore,
        UUID parentDocumentId,
        int chunkIndex,
        String sourceUrl,
        String externalId,
        String title,
        String contentHash,
        String metadata,
        OffsetDateTime createdAt,
        OffsetDateTime lastAccessed,
        double distance
) {
    public SemanticMemory(
            UUID id,
            String content,
            MemorySource source,
            double importanceScore,
            OffsetDateTime createdAt,
            OffsetDateTime lastAccessed,
            double distance
    ) {
        this(id, content, source, importanceScore, null, 0, null, null, null, null, "{}", createdAt, lastAccessed, distance);
    }
}
