package dev.glassbox.domain;

import java.time.OffsetDateTime;
import java.util.UUID;

public record WorkingMemory(UUID id, UUID sessionId, UUID incidentId, MemoryRole role, String content, OffsetDateTime createdAt) {
}
