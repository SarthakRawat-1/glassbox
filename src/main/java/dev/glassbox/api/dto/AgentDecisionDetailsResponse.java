package dev.glassbox.api.dto;

import java.util.List;
import java.util.UUID;

public record AgentDecisionDetailsResponse(
        String summary,
        String recommendedAction,
        String actionType,
        double confidence,
        String severityAssessment,
        List<String> likelyServices,
        List<Evidence> evidence,
        List<String> nextChecks,
        List<String> risks,
        List<String> missingInformation,
        Escalation escalation
) {
    public record Evidence(UUID memoryId, String source, String title, String whyRelevant) {
    }

    public record Escalation(boolean needed, String reason) {
    }
}
