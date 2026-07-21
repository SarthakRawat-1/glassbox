package dev.glassbox.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.glassbox.api.dto.AgentDecisionDetailsResponse;
import dev.glassbox.api.dto.AgentDecisionResponse;
import dev.glassbox.api.dto.DecisionIntegrityResponse;
import dev.glassbox.api.dto.MemoryScoreTraceResponse;
import dev.glassbox.domain.DecisionLog;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class DecisionResponseMapper {

    private static final TypeReference<List<MemoryScoreTraceResponse>> TRACE_TYPE = new TypeReference<>() {
    };

    private final ObjectMapper objectMapper;
    private final DecisionIntegrityService decisionIntegrityService;

    public DecisionResponseMapper(ObjectMapper objectMapper, DecisionIntegrityService decisionIntegrityService) {
        this.objectMapper = objectMapper;
        this.decisionIntegrityService = decisionIntegrityService;
    }

    public AgentDecisionResponse toResponse(DecisionLog decision) {
        return new AgentDecisionResponse(
                decision.id(),
                decision.actionTaken(),
                decision.reasoning(),
                parseDecision(decision),
                decision.memoryIdsUsed(),
                parseTrace(decision.retrievalTrace()),
                decision.actorId(),
                decision.actorType(),
                decision.requestId(),
                new DecisionIntegrityResponse(
                        decision.hashAlgorithm(),
                        decision.previousHash(),
                        decision.decisionHash(),
                        decision.integrityPayload(),
                        decisionIntegrityService.verifyDecisionHash(decision)
                )
        );
    }

    private AgentDecisionDetailsResponse parseDecision(DecisionLog decision) {
        if (decision.decisionPayload() != null && !decision.decisionPayload().isBlank() && !"{}".equals(decision.decisionPayload())) {
            try {
                return objectMapper.readValue(decision.decisionPayload(), AgentDecisionDetailsResponse.class);
            } catch (Exception ignored) {
                // Fall through to a legacy-compatible response.
            }
        }
        return new AgentDecisionDetailsResponse(
                decision.reasoning(),
                decision.actionTaken(),
                "INVESTIGATE",
                0.0,
                "UNKNOWN",
                List.of("unknown"),
                List.of(),
                List.of(),
                List.of(),
                List.of("structured decision payload was not available for this row"),
                new AgentDecisionDetailsResponse.Escalation(false, "Legacy decision row.")
        );
    }

    private List<MemoryScoreTraceResponse> parseTrace(String retrievalTrace) {
        if (retrievalTrace == null || retrievalTrace.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(retrievalTrace, TRACE_TYPE);
        } catch (Exception ex) {
            return List.of();
        }
    }
}
