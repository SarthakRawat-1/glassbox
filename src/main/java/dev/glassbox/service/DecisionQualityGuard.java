package dev.glassbox.service;

import dev.glassbox.api.dto.AgentDecisionDetailsResponse;
import dev.glassbox.domain.SemanticMemory;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class DecisionQualityGuard {

    private static final Set<String> ACTION_TYPES = Set.of("INVESTIGATE", "MITIGATE", "ESCALATE", "ROLLBACK", "COMMUNICATE", "WAIT_AND_MONITOR");
    private static final Set<String> SEVERITIES = Set.of("P0", "P1", "P2", "P3", "UNKNOWN");

    public AgentDecisionDetailsResponse validate(AgentDecisionDetailsResponse decision, List<SemanticMemory> retrievedMemory) {
        if (decision == null) {
            decision = new AgentDecisionDetailsResponse(
                    "Glassbox generated a structured incident recommendation.",
                    "Gather scope, timeline, customer impact, and recent changes before taking mitigations.",
                    "INVESTIGATE",
                    0.0,
                    "UNKNOWN",
                    List.of("unknown"),
                    List.of(),
                    List.of("Confirm impact, timeline, regions, and recent changes."),
                    List.of(),
                    List.of("structured decision payload was empty"),
                    new AgentDecisionDetailsResponse.Escalation(false, "No escalation trigger supplied.")
            );
        }
        Set<UUID> validEvidenceIds = new HashSet<>(retrievedMemory.stream().map(SemanticMemory::id).toList());
        String actionType = ACTION_TYPES.contains(nullToEmpty(decision.actionType()).toUpperCase(Locale.ROOT))
                ? decision.actionType().toUpperCase(Locale.ROOT)
                : "INVESTIGATE";
        String severity = SEVERITIES.contains(nullToEmpty(decision.severityAssessment()).toUpperCase(Locale.ROOT))
                ? decision.severityAssessment().toUpperCase(Locale.ROOT)
                : "UNKNOWN";
        List<AgentDecisionDetailsResponse.Evidence> evidence = safeList(decision.evidence()).stream()
                .filter(item -> item.memoryId() != null && validEvidenceIds.contains(item.memoryId()))
                .limit(8)
                .toList();
        List<String> risks = new ArrayList<>(safeList(decision.risks()));
        if (("ROLLBACK".equals(actionType) || "MITIGATE".equals(actionType)) && risks.isEmpty()) {
            risks.add("Mitigation can have secondary impact; validate blast radius and rollback safety before execution.");
        }
        AgentDecisionDetailsResponse.Escalation escalation = decision.escalation();
        if (escalation == null) {
            escalation = new AgentDecisionDetailsResponse.Escalation(false, "No escalation trigger supplied.");
        }
        if (("P0".equals(severity) || "P1".equals(severity)) && !escalation.needed()) {
            escalation = new AgentDecisionDetailsResponse.Escalation(true, "High-severity assessment requires explicit escalation.");
        }
        String recommendedAction = blankToFallback(decision.recommendedAction(), "Gather scope, timeline, customer impact, and recent changes before taking mitigations.");
        return new AgentDecisionDetailsResponse(
                blankToFallback(decision.summary(), "Glassbox generated a structured incident recommendation."),
                recommendedAction,
                actionType,
                clamp(decision.confidence()),
                severity,
                nonEmpty(safeList(decision.likelyServices()), List.of("unknown")),
                evidence,
                nonEmpty(safeList(decision.nextChecks()), List.of("Confirm impact, timeline, regions, and recent changes.")),
                risks,
                safeList(decision.missingInformation()),
                escalation
        );
    }

    private static double clamp(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return 0.0;
        }
        return Math.max(0.0, Math.min(1.0, value));
    }

    private static <T> List<T> safeList(List<T> values) {
        return values == null ? List.of() : values;
    }

    private static <T> List<T> nonEmpty(List<T> values, List<T> fallback) {
        return values.isEmpty() ? fallback : values;
    }

    private static String blankToFallback(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
