package dev.glassbox.api.dto;

import java.time.OffsetDateTime;
import java.util.UUID;

public record MemoryResponse(
        UUID id,
        String content,
        String source,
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
}
