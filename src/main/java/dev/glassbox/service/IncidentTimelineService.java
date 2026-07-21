package dev.glassbox.service;

import dev.glassbox.api.dto.AgentDecisionResponse;
import dev.glassbox.api.dto.IncidentTimelineResponse;
import dev.glassbox.domain.DecisionLog;
import dev.glassbox.domain.MemoryRole;
import dev.glassbox.domain.WorkingMemory;
import dev.glassbox.repository.DecisionLogRepository;
import dev.glassbox.repository.WorkingMemoryRepository;
import java.time.OffsetDateTime;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class IncidentTimelineService {

    private final IncidentService incidentService;
    private final WorkingMemoryRepository workingMemoryRepository;
    private final DecisionLogRepository decisionLogRepository;
    private final DecisionResponseMapper decisionResponseMapper;

    public IncidentTimelineService(
            IncidentService incidentService,
            WorkingMemoryRepository workingMemoryRepository,
            DecisionLogRepository decisionLogRepository,
            DecisionResponseMapper decisionResponseMapper
    ) {
        this.incidentService = incidentService;
        this.workingMemoryRepository = workingMemoryRepository;
        this.decisionLogRepository = decisionLogRepository;
        this.decisionResponseMapper = decisionResponseMapper;
    }

    public IncidentTimelineResponse timeline(UUID incidentId) {
        incidentService.require(incidentId);
        Queue<AgentDecisionResponse> decisions = new ArrayDeque<>(decisionLogRepository.findByIncident(incidentId).stream()
                .filter(decision -> decision.relatedDecisionId() == null)
                .map(decisionResponseMapper::toResponse)
                .toList());
        List<IncidentTimelineResponse.Entry> entries = workingMemoryRepository.findByIncident(incidentId).stream()
                .map(memory -> toEntry(memory, decisions))
                .toList();
        return new IncidentTimelineResponse(incidentId, OffsetDateTime.now(), entries);
    }

    private static IncidentTimelineResponse.Entry toEntry(WorkingMemory memory, Queue<AgentDecisionResponse> decisions) {
        AgentDecisionResponse decision = memory.role() == MemoryRole.AGENT ? decisions.poll() : null;
        return new IncidentTimelineResponse.Entry(
                memory.id(),
                memory.role().value(),
                memory.content(),
                memory.createdAt(),
                decision
        );
    }
}
