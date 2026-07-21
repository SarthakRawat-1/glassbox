package dev.glassbox.service;

import dev.glassbox.api.dto.AgentDecisionDetailsResponse;
import dev.glassbox.api.dto.AgentDecisionResponse;
import dev.glassbox.api.dto.DecisionIntegrityResponse;
import dev.glassbox.api.dto.IncidentTimelineResponse;
import dev.glassbox.domain.DecisionLog;
import dev.glassbox.domain.MemoryRole;
import dev.glassbox.domain.WorkingMemory;
import dev.glassbox.repository.DecisionLogRepository;
import dev.glassbox.repository.WorkingMemoryRepository;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class IncidentTimelineServiceTest {

    private final IncidentService incidentService = mock(IncidentService.class);
    private final WorkingMemoryRepository workingMemoryRepository = mock(WorkingMemoryRepository.class);
    private final DecisionLogRepository decisionLogRepository = mock(DecisionLogRepository.class);
    private final DecisionResponseMapper decisionResponseMapper = mock(DecisionResponseMapper.class);
    private final IncidentTimelineService service = new IncidentTimelineService(
            incidentService,
            workingMemoryRepository,
            decisionLogRepository,
            decisionResponseMapper
    );

    @Test
    void returnsWorkingMemoryTimelineWithOnlyPrimaryAgentDecisionsAttached() {
        UUID incidentId = UUID.randomUUID();
        UUID agentMemoryId = UUID.randomUUID();
        DecisionLog primaryDecision = decision(UUID.randomUUID(), incidentId, null);
        DecisionLog feedbackDecision = decision(UUID.randomUUID(), incidentId, primaryDecision.id());
        AgentDecisionResponse mappedDecision = response(primaryDecision.id());
        when(workingMemoryRepository.findByIncident(incidentId)).thenReturn(List.of(
                new WorkingMemory(UUID.randomUUID(), UUID.randomUUID(), incidentId, MemoryRole.USER, "checkout latency spiking", OffsetDateTime.now().minusSeconds(2)),
                new WorkingMemory(agentMemoryId, UUID.randomUUID(), incidentId, MemoryRole.AGENT, "check deploy timeline", OffsetDateTime.now().minusSeconds(1))
        ));
        when(decisionLogRepository.findByIncident(incidentId)).thenReturn(List.of(primaryDecision, feedbackDecision));
        when(decisionResponseMapper.toResponse(primaryDecision)).thenReturn(mappedDecision);

        IncidentTimelineResponse timeline = service.timeline(incidentId);

        verify(incidentService).require(incidentId);
        assertThat(timeline.incidentId()).isEqualTo(incidentId);
        assertThat(timeline.entries()).hasSize(2);
        assertThat(timeline.entries().get(0).role()).isEqualTo("user");
        assertThat(timeline.entries().get(0).decision()).isNull();
        assertThat(timeline.entries().get(1).role()).isEqualTo("agent");
        assertThat(timeline.entries().get(1).decision()).isEqualTo(mappedDecision);
    }

    private static DecisionLog decision(UUID decisionId, UUID incidentId, UUID relatedDecisionId) {
        return new DecisionLog(
                decisionId,
                incidentId,
                OffsetDateTime.now(),
                "check deploy timeline",
                "reasoning",
                "{}",
                List.of(),
                "[]",
                "engineer@example.com",
                "engineer",
                "request-1",
                "GENESIS",
                "hash",
                "SHA-256",
                "{}",
                relatedDecisionId
        );
    }

    private static AgentDecisionResponse response(UUID decisionId) {
        return new AgentDecisionResponse(
                decisionId,
                "check deploy timeline",
                "reasoning",
                new AgentDecisionDetailsResponse(
                        "summary",
                        "check deploy timeline",
                        "INVESTIGATE",
                        0.8,
                        "SEV2",
                        List.of("checkout"),
                        List.of(),
                        List.of(),
                        List.of(),
                        List.of(),
                        new AgentDecisionDetailsResponse.Escalation(false, "No escalation trigger detected.")
                ),
                List.of(),
                List.of(),
                "engineer@example.com",
                "engineer",
                "request-1",
                new DecisionIntegrityResponse("SHA-256", "GENESIS", "hash", "{}", true)
        );
    }
}
