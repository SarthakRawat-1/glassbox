package dev.glassbox.service;

import dev.glassbox.api.dto.DecisionIntegrityResponse;
import dev.glassbox.api.dto.ReplayResponse;
import dev.glassbox.domain.DecisionLog;
import dev.glassbox.domain.SemanticMemory;
import dev.glassbox.domain.WorkingMemory;
import dev.glassbox.repository.DecisionLogRepository;
import dev.glassbox.repository.SemanticMemoryRepository;
import dev.glassbox.repository.WorkingMemoryRepository;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

@Service
public class ReplayService {

    private final DecisionLogRepository decisionLogRepository;
    private final SemanticMemoryRepository semanticMemoryRepository;
    private final WorkingMemoryRepository workingMemoryRepository;
    private final DecisionIntegrityService decisionIntegrityService;

    public ReplayService(
            DecisionLogRepository decisionLogRepository,
            SemanticMemoryRepository semanticMemoryRepository,
            WorkingMemoryRepository workingMemoryRepository,
            DecisionIntegrityService decisionIntegrityService
    ) {
        this.decisionLogRepository = decisionLogRepository;
        this.semanticMemoryRepository = semanticMemoryRepository;
        this.workingMemoryRepository = workingMemoryRepository;
        this.decisionIntegrityService = decisionIntegrityService;
    }

    public ReplayResponse replay(UUID decisionId) {
        DecisionLog decision = decisionLogRepository.findById(decisionId)
                .orElseThrow(() -> new NotFoundException("Decision not found: " + decisionId));
        List<ReplayResponse.MemorySnapshot> asOf = snapshots(
                semanticMemoryRepository.findByIdsAsOf(decision.memoryIdsUsed(), decision.decidedAt()),
                workingMemoryRepository.findByIdsAsOf(decision.memoryIdsUsed(), decision.decidedAt()));
        List<ReplayResponse.MemorySnapshot> current = snapshots(
                semanticMemoryRepository.findByIds(decision.memoryIdsUsed()),
                workingMemoryRepository.findByIds(decision.memoryIdsUsed()));
        return new ReplayResponse(
                decision.id(),
                decision.decidedAt(),
                decision.actionTaken(),
                decision.reasoning(),
                decision.actorId(),
                decision.actorType(),
                decision.requestId(),
                new DecisionIntegrityResponse(
                        decision.hashAlgorithm(),
                        decision.previousHash(),
                        decision.decisionHash(),
                        decision.integrityPayload(),
                        decisionIntegrityService.verifyDecisionHash(decision)
                ),
                diffs(asOf, current),
                asOf,
                current
        );
    }

    private static List<ReplayResponse.MemorySnapshot> snapshots(List<SemanticMemory> semantic, List<WorkingMemory> working) {
        return java.util.stream.Stream.concat(
                        semantic.stream().map(memory -> new ReplayResponse.MemorySnapshot(
                                memory.id(), "semantic", memory.content(), memory.source().value(), memory.createdAt())),
                        working.stream().map(memory -> new ReplayResponse.MemorySnapshot(
                                memory.id(), "working", memory.content(), memory.role().value(), memory.createdAt())))
                .sorted(Comparator.comparing(ReplayResponse.MemorySnapshot::capturedAt))
                .toList();
    }

    private static List<ReplayResponse.MemoryDiff> diffs(List<ReplayResponse.MemorySnapshot> asOf, List<ReplayResponse.MemorySnapshot> current) {
        Map<UUID, ReplayResponse.MemorySnapshot> asOfById = asOf.stream()
                .collect(Collectors.toMap(ReplayResponse.MemorySnapshot::id, Function.identity(), (left, right) -> left));
        Map<UUID, ReplayResponse.MemorySnapshot> currentById = current.stream()
                .collect(Collectors.toMap(ReplayResponse.MemorySnapshot::id, Function.identity(), (left, right) -> left));
        return java.util.stream.Stream.concat(
                        asOfById.values().stream().map(snapshot -> {
                            ReplayResponse.MemorySnapshot now = currentById.get(snapshot.id());
                            if (now == null) {
                                return new ReplayResponse.MemoryDiff(snapshot.id(), "missing_now", "Evidence existed at decision time but is not present now.");
                            }
                            if (!snapshot.content().equals(now.content())) {
                                return new ReplayResponse.MemoryDiff(snapshot.id(), "content_changed", "Evidence content differs from the decision-time snapshot.");
                            }
                            return new ReplayResponse.MemoryDiff(snapshot.id(), "unchanged", "Evidence content matches the decision-time snapshot.");
                        }),
                        currentById.values().stream()
                                .filter(snapshot -> !asOfById.containsKey(snapshot.id()))
                                .map(snapshot -> new ReplayResponse.MemoryDiff(snapshot.id(), "new_now", "Evidence exists now but was not available at decision time."))
                )
                .sorted(Comparator.comparing(diff -> diff.id().toString()))
                .toList();
    }
}
