package dev.glassbox.api.dto;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record IncidentTimelineResponse(
        UUID incidentId,
        OffsetDateTime loadedAt,
        List<Entry> entries
) {
    public record Entry(
            UUID id,
            String role,
            String content,
            OffsetDateTime createdAt,
            AgentDecisionResponse decision
    ) {
    }
}
