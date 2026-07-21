package dev.glassbox.api.dto;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record ReplayResponse(
        UUID decisionId,
        OffsetDateTime decidedAt,
        String actionTaken,
        String reasoning,
        String actorId,
        String actorType,
        String requestId,
        DecisionIntegrityResponse integrity,
        List<MemoryDiff> memoryDiffs,
        List<MemorySnapshot> asOfMemory,
        List<MemorySnapshot> currentMemory
) {
    public record MemorySnapshot(UUID id, String kind, String content, String sourceOrRole, OffsetDateTime capturedAt) {
    }

    public record MemoryDiff(UUID id, String changeType, String detail) {
    }
}
