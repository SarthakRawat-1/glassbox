package dev.glassbox.domain;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record DecisionLog(
        UUID id,
        UUID incidentId,
        OffsetDateTime decidedAt,
        String actionTaken,
        String reasoning,
        String decisionPayload,
        List<UUID> memoryIdsUsed,
        String retrievalTrace,
        String actorId,
        String actorType,
        String requestId,
        String previousHash,
        String decisionHash,
        String hashAlgorithm,
        String integrityPayload,
        UUID relatedDecisionId
) {
}
