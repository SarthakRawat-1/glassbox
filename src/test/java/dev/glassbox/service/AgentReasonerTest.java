package dev.glassbox.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.glassbox.domain.MemorySource;
import dev.glassbox.domain.SemanticMemory;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.beans.factory.ObjectProvider;

class AgentReasonerTest {

    private AgentReasoner reasoner;

    @BeforeEach
    void setUp() {
        ObjectProvider<ChatClient.Builder> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(null);
        ObjectProvider<ToolCallbackProvider> toolProviders = mock(ObjectProvider.class);
        when(toolProviders.stream()).thenReturn(java.util.stream.Stream.empty());
        reasoner = new AgentReasoner(provider, toolProviders, null, new ObjectMapper(), new DecisionQualityGuard(), properties());
    }

    private static dev.glassbox.config.GlassboxProperties properties() {
        return new dev.glassbox.config.GlassboxProperties(
                new dev.glassbox.config.GlassboxProperties.Security("dev-only-change-me-dev-only-change-me", 480),
                new dev.glassbox.config.GlassboxProperties.Redis(false, "glassbox", 1440, 60, 20, 60, 180),
                new dev.glassbox.config.GlassboxProperties.Cors(java.util.List.of("http://localhost:3000")),
                new dev.glassbox.config.GlassboxProperties.Memory(5, 10, 1),
                new dev.glassbox.config.GlassboxProperties.Bedrock("amazon.titan-embed-text-v2:0", 1024, false, false),
                new dev.glassbox.config.GlassboxProperties.Ollama("http://localhost:11434", "qwen3-embedding:0.6b", 1024, false),
                new dev.glassbox.config.GlassboxProperties.Taxonomy(java.util.Map.of()),
                new dev.glassbox.config.GlassboxProperties.Mcp("https://cockroachlabs.cloud/mcp", "", "", false)
        );
    }

    @Test
    void usesSemanticMemoryInReasoning() {
        SemanticMemory memory = new SemanticMemory(
                UUID.randomUUID(),
                "Payments gateway timeouts followed the last checkout deploy.",
                MemorySource.POSTMORTEM,
                1.0,
                OffsetDateTime.now(),
                null,
                0.1
        );

        AgentReasoner.AgentReasoning result = reasoner.reason("checkout latency is up", List.of(memory), List.of());

        assertThat(result.actionTaken()).contains("timeout");
        assertThat(result.reasoning()).contains("postmortem");
        assertThat(result.decision().evidence()).hasSize(1);
        assertThat(result.decision().confidence()).isBetween(0.0, 1.0);
    }

    @Test
    void infersServicesFromEndpointAndOperationalTermsWithoutCompanySpecificTaxonomy() {
        SemanticMemory memory = new SemanticMemory(
                UUID.randomUUID(),
                "Webhook queue depth is growing while booking creation returns 502 responses.",
                MemorySource.SLACK_EXPORT,
                1.0,
                UUID.randomUUID(),
                0,
                "https://github.com/example/product/docs/bookings.md",
                "example/product:docs/bookings.md",
                "docs/bookings.md",
                "hash",
                "{\"source_fields\":{\"path\":\"docs/bookings.md\"}}",
                OffsetDateTime.now(),
                null,
                0.1
        );

        AgentReasoner.AgentReasoning result = reasoner.reason(
                "api.cal.com/v2/bookings is returning intermittent 502s and gateway retries increased",
                List.of(memory),
                List.of());

        assertThat(result.decision().likelyServices())
                .contains("bookings", "booking api", "gateway")
                .doesNotContain("unknown", "cal");
        assertThat(result.reasoning()).contains("bookings");
    }

    @Test
    void recommendsMitigationForRetryQueueAndDatabasePressure() {
        SemanticMemory memory = new SemanticMemory(
                UUID.randomUUID(),
                "Runbook: cap gateway retries, pause non-critical webhook workers, and protect booking creation when database CPU is elevated.",
                MemorySource.RUNBOOK,
                1.0,
                UUID.randomUUID(),
                0,
                null,
                "runbook:retry-pressure",
                "Booking API incident runbook",
                "hash",
                "{}",
                OffsetDateTime.now(),
                null,
                0.1
        );

        AgentReasoner.AgentReasoning result = reasoner.reason(
                "The gateway retry count is climbing and webhook queue depth is growing, but database CPU is elevated without full saturation. What mitigation should we try first?",
                List.of(memory),
                List.of());

        assertThat(result.decision().actionType()).isEqualTo("MITIGATE");
        assertThat(result.decision().severityAssessment()).isEqualTo("P2");
        assertThat(result.actionTaken()).contains("Cap retry amplification");
        assertThat(result.decision().likelyServices()).contains("gateway", "webhook", "queue", "database");
        assertThat(result.decision().nextChecks()).anySatisfy(check -> assertThat(check).contains("Cap gateway retries"));
    }
}
