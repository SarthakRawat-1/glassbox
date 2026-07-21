package dev.glassbox.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import dev.glassbox.domain.DecisionLog;
import dev.glassbox.domain.MemoryRole;
import dev.glassbox.domain.WorkingMemory;
import dev.glassbox.repository.DecisionLogRepository;
import dev.glassbox.repository.SemanticMemoryRepository;
import dev.glassbox.repository.WorkingMemoryRepository;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ReplayServiceTest {

    @Mock
    DecisionLogRepository decisionLogRepository;

    @Mock
    SemanticMemoryRepository semanticMemoryRepository;

    @Mock
    WorkingMemoryRepository workingMemoryRepository;

    @Mock
    DecisionIntegrityService decisionIntegrityService;

    @InjectMocks
    ReplayService replayService;

    @Test
    void assemblesAsOfAndCurrentMemorySnapshots() {
        UUID decisionId = UUID.randomUUID();
        UUID memoryId = UUID.randomUUID();
        OffsetDateTime decidedAt = OffsetDateTime.now();
        DecisionLog decision = new DecisionLog(
                decisionId,
                UUID.randomUUID(),
                decidedAt,
                "act",
                "why",
                "{}",
                List.of(memoryId),
                "[]",
                "demo-engineer",
                "engineer",
                "req-1",
                "GENESIS",
                "abc123",
                "SHA-256",
                "{}",
                null
        );
        WorkingMemory asOf = new WorkingMemory(memoryId, UUID.randomUUID(), decision.incidentId(), MemoryRole.USER, "old", decidedAt.minusSeconds(1));
        WorkingMemory current = new WorkingMemory(memoryId, UUID.randomUUID(), decision.incidentId(), MemoryRole.USER, "new", decidedAt.plusSeconds(1));

        when(decisionLogRepository.findById(decisionId)).thenReturn(Optional.of(decision));
        when(semanticMemoryRepository.findByIdsAsOf(decision.memoryIdsUsed(), decidedAt)).thenReturn(List.of());
        when(semanticMemoryRepository.findByIds(decision.memoryIdsUsed())).thenReturn(List.of());
        when(workingMemoryRepository.findByIdsAsOf(decision.memoryIdsUsed(), decidedAt)).thenReturn(List.of(asOf));
        when(workingMemoryRepository.findByIds(decision.memoryIdsUsed())).thenReturn(List.of(current));
        when(decisionIntegrityService.verifyDecisionHash(decision)).thenReturn(true);

        var response = replayService.replay(decisionId);

        assertThat(response.asOfMemory()).extracting("content").containsExactly("old");
        assertThat(response.currentMemory()).extracting("content").containsExactly("new");
        assertThat(response.integrity().valid()).isTrue();
        assertThat(response.memoryDiffs()).extracting("changeType").containsExactly("content_changed");
    }
}
