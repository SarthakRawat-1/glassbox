package dev.glassbox.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.glassbox.config.GlassboxProperties;
import dev.glassbox.domain.AuditActor;
import dev.glassbox.domain.DecisionLog;
import dev.glassbox.domain.MemoryRole;
import dev.glassbox.domain.RankedSemanticMemory;
import dev.glassbox.domain.SemanticMemory;
import dev.glassbox.domain.WorkingMemory;
import dev.glassbox.repository.DecisionLogRepository;
import dev.glassbox.repository.SemanticMemoryRepository;
import dev.glassbox.repository.WorkingMemoryRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class AgentOrchestrationService {

    private static final Logger log = LoggerFactory.getLogger(AgentOrchestrationService.class);

    private final IncidentService incidentService;
    private final HybridMemoryRetrievalService hybridMemoryRetrievalService;
    private final AgentReasoner agentReasoner;
    private final SemanticMemoryRepository semanticMemoryRepository;
    private final WorkingMemoryRepository workingMemoryRepository;
    private final DecisionLogRepository decisionLogRepository;
    private final CockroachRetryExecutor retryExecutor;
    private final GlassboxProperties properties;
    private final TransactionTemplate transactionTemplate;
    private final ObjectMapper objectMapper;
    private final DecisionIntegrityService decisionIntegrityService;

    public AgentOrchestrationService(
            IncidentService incidentService,
            HybridMemoryRetrievalService hybridMemoryRetrievalService,
            AgentReasoner agentReasoner,
            SemanticMemoryRepository semanticMemoryRepository,
            WorkingMemoryRepository workingMemoryRepository,
            DecisionLogRepository decisionLogRepository,
            CockroachRetryExecutor retryExecutor,
            GlassboxProperties properties,
            TransactionTemplate transactionTemplate,
            ObjectMapper objectMapper,
            DecisionIntegrityService decisionIntegrityService
    ) {
        this.incidentService = incidentService;
        this.hybridMemoryRetrievalService = hybridMemoryRetrievalService;
        this.agentReasoner = agentReasoner;
        this.semanticMemoryRepository = semanticMemoryRepository;
        this.workingMemoryRepository = workingMemoryRepository;
        this.decisionLogRepository = decisionLogRepository;
        this.retryExecutor = retryExecutor;
        this.properties = properties;
        this.transactionTemplate = transactionTemplate;
        this.objectMapper = objectMapper;
        this.decisionIntegrityService = decisionIntegrityService;
    }

    public DecisionLog handleMessage(UUID incidentId, UUID sessionId, String message) {
        return handleMessage(incidentId, sessionId, message, AuditActor.system());
    }

    public DecisionLog handleMessage(UUID incidentId, UUID sessionId, String message, AuditActor actor) {
        incidentService.require(incidentId);
        List<RankedSemanticMemory> rankedMemory = hybridMemoryRetrievalService.retrieve(message);
        List<SemanticMemory> semanticMemory = rankedMemory.stream().map(RankedSemanticMemory::memory).toList();
        List<WorkingMemory> recentMemory = workingMemoryRepository.recentForSession(sessionId, properties.memory().recentTurns());
        AgentReasoner.AgentReasoning reasoning = agentReasoner.reason(message, semanticMemory, recentMemory);
        List<UUID> memoryIds = new ArrayList<>();
        semanticMemory.stream().map(SemanticMemory::id).forEach(memoryIds::add);
        recentMemory.stream().map(WorkingMemory::id).forEach(memoryIds::add);
        semanticMemoryRepository.markAccessed(semanticMemory.stream().map(SemanticMemory::id).toList());
        String retrievalTrace = serializeTrace(rankedMemory);
        return retryExecutor.execute(() -> transactionTemplate.execute(status ->
                persistAgentTurn(incidentId, sessionId, message, reasoning, memoryIds, retrievalTrace, actor)));
    }

    private DecisionLog persistAgentTurn(
            UUID incidentId,
            UUID sessionId,
            String message,
            AgentReasoner.AgentReasoning reasoning,
            List<UUID> preFetchedMemoryIds,
            String retrievalTrace,
            AuditActor actor
    ) {
        // CockroachDB's serializable transaction makes the user turn, agent turn, and audit row atomic.
        WorkingMemory userTurn = workingMemoryRepository.insert(sessionId, incidentId, MemoryRole.USER, message);
        WorkingMemory agentTurn = workingMemoryRepository.insert(sessionId, incidentId, MemoryRole.AGENT, reasoning.actionTaken());
        List<UUID> usedIds = new ArrayList<>(preFetchedMemoryIds);
        usedIds.add(userTurn.id());
        usedIds.add(agentTurn.id());
        String previousHash = decisionLogRepository.findLatestHashByIncident(incidentId).orElse(null);
        DecisionIntegrityService.DecisionIntegrity integrity = decisionIntegrityService.create(
                incidentId, reasoning.actionTaken(), reasoning.reasoning(), reasoning.decisionPayload(), usedIds, retrievalTrace, null, actor, previousHash);
        DecisionLog decision = decisionLogRepository.insert(
                incidentId,
                reasoning.actionTaken(),
                reasoning.reasoning(),
                reasoning.decisionPayload(),
                usedIds,
                retrievalTrace,
                actor.id(),
                actor.type(),
                actor.requestId(),
                integrity,
                null
        );
        log.info("agent_decision incident_id={} decision_id={}", incidentId, decision.id());
        return decision;
    }

    private String serializeTrace(List<RankedSemanticMemory> rankedMemory) {
        try {
            return objectMapper.writeValueAsString(rankedMemory.stream()
                    .map(RankedSemanticMemory::trace)
                    .map(MemoryTraceMapper::toResponse)
                    .toList());
        } catch (Exception ex) {
            log.warn("retrieval_trace_serialization_failed", ex);
            return "[]";
        }
    }
}
