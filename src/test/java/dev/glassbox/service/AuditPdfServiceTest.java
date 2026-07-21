package dev.glassbox.service;

import static org.assertj.core.api.Assertions.assertThat;

import dev.glassbox.api.dto.AgentDecisionResponse;
import dev.glassbox.api.dto.AgentDecisionDetailsResponse;
import dev.glassbox.api.dto.AuditExportResponse;
import dev.glassbox.api.dto.AuditIntegrityResponse;
import dev.glassbox.api.dto.DecisionIntegrityResponse;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AuditPdfServiceTest {

    @Test
    void rendersPdfBytes() {
        AuditPdfService service = new AuditPdfService();
        UUID decisionId = UUID.randomUUID();
        AuditExportResponse export = new AuditExportResponse(
                UUID.randomUUID(),
                OffsetDateTime.now(),
                "Glassbox Incident Decision Audit",
                "Decision provenance and integrity",
                new AuditIntegrityResponse("SHA-256", true, 1, "abc123",
                        List.of(new AuditIntegrityResponse.Decision(decisionId, 1, "GENESIS", "abc123", "abc123", true, true, true))),
                List.of(new AgentDecisionResponse(
                        decisionId,
                        "rollback",
                        "latency matched prior incident",
                        new AgentDecisionDetailsResponse(
                                "Matched prior latency incident.",
                                "rollback",
                                "ROLLBACK",
                                0.86,
                                "P1",
                                List.of("checkout"),
                                List.of(),
                                List.of("check deploy timeline"),
                                List.of("verify rollback safety"),
                                List.of(),
                                new AgentDecisionDetailsResponse.Escalation(true, "customer impact")
                        ),
                        List.of(UUID.randomUUID()),
                        List.of(),
                        "demo-engineer",
                        "engineer",
                        "req-1",
                        new DecisionIntegrityResponse("SHA-256", "GENESIS", "abc123", "{}", true)
                )));

        byte[] pdf = service.render(export);

        assertThat(pdf).startsWith("%PDF".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        assertThat(pdf.length).isGreaterThan(500);
    }
}
