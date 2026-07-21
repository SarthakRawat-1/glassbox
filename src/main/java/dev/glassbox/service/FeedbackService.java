package dev.glassbox.service;

import dev.glassbox.domain.AuditActor;
import dev.glassbox.domain.DecisionLog;
import dev.glassbox.domain.FeedbackVerdict;
import dev.glassbox.repository.DecisionLogRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class FeedbackService {

    private final DecisionLogRepository decisionLogRepository;
    private final DecisionIntegrityService decisionIntegrityService;

    public FeedbackService(DecisionLogRepository decisionLogRepository, DecisionIntegrityService decisionIntegrityService) {
        this.decisionLogRepository = decisionLogRepository;
        this.decisionIntegrityService = decisionIntegrityService;
    }

    public DecisionLog record(UUID decisionId, FeedbackVerdict verdict, String comment) {
        return record(decisionId, verdict, comment, AuditActor.system());
    }

    public DecisionLog record(UUID decisionId, FeedbackVerdict verdict, String comment, AuditActor actor) {
        DecisionLog original = decisionLogRepository.findById(decisionId)
                .orElseThrow(() -> new NotFoundException("Decision not found: " + decisionId));
        String reasoning = comment == null || comment.isBlank() ? "Engineer marked decision " + verdict : comment;
        String actionTaken = "feedback:" + verdict.name().toLowerCase();
        String retrievalTrace = "[]";
        String decisionPayload = "{}";
        String previousHash = decisionLogRepository.findLatestHashByIncident(original.incidentId()).orElse(null);
        DecisionIntegrityService.DecisionIntegrity integrity = decisionIntegrityService.create(
                original.incidentId(), actionTaken, reasoning, decisionPayload, original.memoryIdsUsed(), retrievalTrace, original.id(), actor, previousHash);
        return decisionLogRepository.insert(
                original.incidentId(),
                actionTaken,
                reasoning,
                decisionPayload,
                original.memoryIdsUsed(),
                retrievalTrace,
                actor.id(),
                actor.type(),
                actor.requestId(),
                integrity,
                original.id()
        );
    }
}
