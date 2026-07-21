package dev.glassbox.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.glassbox.domain.AuditActor;
import dev.glassbox.domain.DecisionLog;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DecisionIntegrityServiceTest {

    private final DecisionIntegrityService service = new DecisionIntegrityService(new ObjectMapper());

    @Test
    void createsStableTamperEvidentChain() {
        UUID incidentId = UUID.randomUUID();
        UUID memoryId = UUID.randomUUID();
        AuditActor actor = new AuditActor("alice", "engineer", "req-1");

        var first = service.create(incidentId, "rollback", "matched memory", "{}", List.of(memoryId), "[]", null, actor, null);
        var second = service.create(incidentId, "feedback:correct", "confirmed", "{}", List.of(memoryId), "[]", UUID.randomUUID(), actor, first.decisionHash());

        DecisionLog firstRow = row(UUID.randomUUID(), incidentId, first, null);
        DecisionLog secondRow = row(UUID.randomUUID(), incidentId, second, firstRow.id());

        var verification = service.verify(List.of(firstRow, secondRow));

        assertThat(first.previousHash()).isEqualTo("GENESIS");
        assertThat(second.previousHash()).isEqualTo(first.decisionHash());
        assertThat(service.verifyDecisionHash(firstRow)).isTrue();
        assertThat(verification.valid()).isTrue();
        assertThat(verification.chainHead()).isEqualTo(second.decisionHash());
    }

    @Test
    void verifiesHashWhenStoredJsonPayloadFormattingChanges() throws Exception {
        UUID incidentId = UUID.randomUUID();
        UUID memoryId = UUID.randomUUID();
        AuditActor actor = new AuditActor("alice", "engineer", "req-1");

        var integrity = service.create(
                incidentId,
                "cap gateway retries",
                "matched memory",
                "{\"summary\":\"ok\",\"confidence\":0.9}",
                List.of(memoryId),
                "[{\"memoryId\":\"%s\",\"finalScore\":1.0}]".formatted(memoryId),
                null,
                actor,
                null);
        String prettyPayload = new ObjectMapper().writerWithDefaultPrettyPrinter()
                .writeValueAsString(new ObjectMapper().readValue(integrity.integrityPayload(), Object.class));

        DecisionLog row = new DecisionLog(
                UUID.randomUUID(),
                incidentId,
                OffsetDateTime.now(),
                "cap gateway retries",
                "matched memory",
                "{\"summary\":\"ok\",\"confidence\":0.9}",
                List.of(memoryId),
                "[{\"memoryId\":\"%s\",\"finalScore\":1.0}]".formatted(memoryId),
                "alice",
                "engineer",
                "req-1",
                integrity.previousHash(),
                integrity.decisionHash(),
                integrity.hashAlgorithm(),
                prettyPayload,
                null
        );

        assertThat(service.verifyDecisionHash(row)).isTrue();
    }

    private static DecisionLog row(UUID id, UUID incidentId, DecisionIntegrityService.DecisionIntegrity integrity, UUID relatedDecisionId) {
        return new DecisionLog(
                id,
                incidentId,
                OffsetDateTime.now(),
                "rollback",
                "matched memory",
                "{}",
                List.of(UUID.randomUUID()),
                "[]",
                "alice",
                "engineer",
                "req-1",
                integrity.previousHash(),
                integrity.decisionHash(),
                integrity.hashAlgorithm(),
                integrity.integrityPayload(),
                relatedDecisionId
        );
    }
}
