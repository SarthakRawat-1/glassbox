package dev.glassbox.api.dto;

import java.util.List;
import java.util.UUID;

public record AgentDecisionResponse(
        UUID decisionId,
        String actionTaken,
        String reasoning,
        AgentDecisionDetailsResponse decision,
        List<UUID> memoryIdsUsed,
        List<MemoryScoreTraceResponse> retrievalTrace,
        String actorId,
        String actorType,
        String requestId,
        DecisionIntegrityResponse integrity
) {
}
