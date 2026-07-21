package dev.glassbox.api.dto;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record AuditExportResponse(
        UUID incidentId,
        OffsetDateTime exportedAt,
        String reportType,
        String complianceScope,
        AuditIntegrityResponse integrity,
        List<AgentDecisionResponse> decisions
) {
}
